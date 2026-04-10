from fastapi import FastAPI, HTTPException, status
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from typing import Optional, Dict, Any
import structlog
import uvicorn
import numpy as np
import pandas as pd
from datetime import datetime, time
import joblib
import os
import json
from prometheus_client import Counter, Histogram, generate_latest, CONTENT_TYPE_LATEST
from fastapi import Response
from sklearn.ensemble import IsolationForest
from sklearn.preprocessing import StandardScaler
from sklearn.pipeline import Pipeline

# Configure structured logging
structlog.configure(
    processors=[
        structlog.stdlib.filter_by_level,
        structlog.stdlib.add_logger_name,
        structlog.stdlib.add_log_level,
        structlog.stdlib.PositionalArgumentsFormatter(),
        structlog.processors.TimeStamper(fmt="iso"),
        structlog.processors.StackInfoRenderer(),
        structlog.processors.format_exc_info,
        structlog.processors.UnicodeDecoder(),
        structlog.processors.JSONRenderer()
    ],
    context_class=dict,
    logger_factory=structlog.stdlib.LoggerFactory(),
    wrapper_class=structlog.stdlib.BoundLogger,
    cache_logger_on_first_use=True,
)

logger = structlog.get_logger()

# Prometheus metrics
prediction_counter = Counter('ml_predictions_total', 'Total ML predictions', ['risk_label'])
prediction_duration = Histogram('ml_prediction_duration_seconds', 'ML prediction duration')
model_load_counter = Counter('model_loads_total', 'Model loads')

# Pydantic models
class ExpenseFeatures(BaseModel):
    employeeId: str = Field(..., description="Employee ID")
    amount: float = Field(..., gt=0, description="Expense amount")
    category: str = Field(..., description="Expense category")
    timestamp: str = Field(..., description="ISO timestamp")
    description: str = Field(..., min_length=1, description="Expense description")
    totalDailyExpenses: Optional[float] = Field(None, ge=0, description="Total daily expenses for employee")
    expenseCountToday: Optional[int] = Field(None, ge=0, description="Number of expenses today")
    averageDailyExpense: Optional[float] = Field(None, ge=0, description="Average daily expense")

class FraudPrediction(BaseModel):
    fraud_probability: float = Field(..., ge=0, le=1, description="Fraud probability (0-1)")
    risk_label: str = Field(..., description="Risk level: LOW, MEDIUM, HIGH")
    confidence: float = Field(..., ge=0, le=1, description="Model confidence")
    features_used: list[str] = Field(..., description="Features used for prediction")
    model_version: str = Field(..., description="Model version")

class HealthResponse(BaseModel):
    status: str
    model_loaded: bool
    timestamp: str

# Initialize FastAPI app
app = FastAPI(
    title="Expense Fraud Detection ML Service",
    description="Machine Learning service for expense fraud detection",
    version="1.0.0",
    docs_url="/docs",
    redoc_url="/redoc"
)

# Add CORS middleware
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Global variables
model = None
scaler = None
model_version = "1.0.0"
feature_columns = [
    'amount', 'hour_of_day', 'day_of_week', 'is_weekend', 'is_late_night',
    'amount_log', 'total_daily_expenses', 'expense_count_today', 
    'avg_daily_expense_ratio', 'category_encoded'
]

class FraudDetectionModel:
    """Fraud detection model using Isolation Forest for anomaly detection"""
    
    def __init__(self):
        self.model = None
        self.scaler = None
        self.category_mapping = {
            'TRAVEL': 1, 'FOOD': 2, 'HOTEL': 3, 'TRANSPORT': 4,
            'ENTERTAINMENT': 5, 'OFFICE': 6, 'OTHER': 7
        }
        
    def train_mock_model(self):
        """Train a mock model with simulated data"""
        logger.info("Training mock fraud detection model")
        
        # Generate mock training data
        np.random.seed(42)
        n_samples = 10000
        
        # Create realistic expense patterns
        data = {
            'amount': np.concatenate([
                np.random.exponential(5000, n_samples//2),  # Normal expenses
                np.random.exponential(15000, n_samples//4),  # Higher expenses
                np.random.uniform(20000, 100000, n_samples//4)  # Very high expenses
            ]),
            'hour_of_day': np.random.randint(0, 24, n_samples),
            'day_of_week': np.random.randint(0, 7, n_samples),
            'is_weekend': np.random.choice([0, 1], n_samples, p=[0.7, 0.3]),
            'is_late_night': np.random.choice([0, 1], n_samples, p=[0.85, 0.15]),
            'total_daily_expenses': np.random.exponential(10000, n_samples),
            'expense_count_today': np.random.poisson(3, n_samples),
            'category_encoded': np.random.choice([1, 2, 3, 4, 5, 6, 7], n_samples)
        }
        
        df = pd.DataFrame(data)
        
        # Feature engineering
        df['amount_log'] = np.log1p(df['amount'])
        df['avg_daily_expense_ratio'] = df['amount'] / (df['total_daily_expenses'] + 1)
        
        # Prepare features
        X = df[feature_columns]
        
        # Create pipeline with scaler and model
        self.model = Pipeline([
            ('scaler', StandardScaler()),
            ('isolation_forest', IsolationForest(
                contamination=0.15,  # Expected fraud rate
                random_state=42,
                n_estimators=100
            ))
        ])
        
        # Train the model
        self.model.fit(X)
        
        logger.info("Mock model training completed")
        return True
    
    def predict(self, features: Dict[str, Any]) -> tuple[float, str, float]:
        """Make fraud prediction"""
        try:
            # Prepare feature vector
            feature_vector = self._prepare_features(features)
            
            # Make prediction
            prediction = self.model.decision_function([feature_vector])[0]
            
            # Convert to probability (0-1 scale)
            # Isolation Forest returns anomaly scores, we need to convert to probability
            fraud_probability = self._score_to_probability(prediction)
            
            # Determine risk level
            if fraud_probability < 0.3:
                risk_label = "LOW"
            elif fraud_probability < 0.7:
                risk_label = "MEDIUM"
            else:
                risk_label = "HIGH"
            
            # Calculate confidence based on score magnitude
            confidence = min(abs(prediction) / 2.0, 1.0)
            
            return fraud_probability, risk_label, confidence
            
        except Exception as e:
            logger.error("Prediction failed", error=str(e))
            raise HTTPException(
                status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
                detail="Prediction failed"
            )
    
    def _prepare_features(self, features: Dict[str, Any]) -> list:
        """Prepare features for prediction"""
        try:
            # Parse timestamp
            timestamp = datetime.fromisoformat(features['timestamp'].replace('Z', '+00:00'))
            hour_of_day = timestamp.hour
            day_of_week = timestamp.weekday()
            is_weekend = 1 if day_of_week >= 5 else 0
            is_late_night = 1 if hour_of_day >= 22 or hour_of_day <= 6 else 0
            
            # Prepare feature vector
            vector = [
                features['amount'],
                hour_of_day,
                day_of_week,
                is_weekend,
                is_late_night,
                np.log1p(features['amount']),  # amount_log
                features.get('totalDailyExpenses', 0),
                features.get('expenseCountToday', 0),
                features['amount'] / max(features.get('totalDailyExpenses', 1), 1),  # avg_daily_expense_ratio
                self.category_mapping.get(features['category'], 7)  # category_encoded
            ]
            
            return vector
            
        except Exception as e:
            logger.error("Feature preparation failed", error=str(e))
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Invalid feature data"
            )
    
    def _score_to_probability(self, score: float) -> float:
        """Convert isolation forest score to probability"""
        # Isolation Forest returns negative scores for anomalies
        # We'll transform this to a 0-1 probability scale
        # More negative = higher probability of fraud
        probability = 1 / (1 + np.exp(score))
        return max(0.0, min(1.0, probability))

# Initialize model
fraud_model = FraudDetectionModel()

@app.on_event("startup")
async def startup_event():
    """Initialize the ML model on startup"""
    global model, scaler
    
    try:
        logger.info("Starting ML service initialization")
        
        # Try to load existing model
        model_path = "models/fraud_model.pkl"
        if os.path.exists(model_path):
            logger.info("Loading existing model from disk")
            model = joblib.load(model_path)
            model_load_counter.inc()
        else:
            logger.info("No existing model found, training new model")
            fraud_model.train_mock_model()
            model = fraud_model.model
            
            # Save model for future use
            os.makedirs("models", exist_ok=True)
            joblib.dump(model, model_path)
            logger.info("Model saved to disk")
        
        logger.info("ML service initialization completed")
        
    except Exception as e:
        logger.error("Failed to initialize ML service", error=str(e))
        raise

@app.post("/predict", response_model=FraudPrediction)
@prediction_duration.time()
async def predict_fraud(expense: ExpenseFeatures):
    """Predict fraud probability for an expense"""
    try:
        logger.info("Received fraud prediction request", employeeId=expense.employeeId, amount=expense.amount)
        
        # Convert to dict
        features = expense.dict()
        
        # Make prediction
        fraud_probability, risk_label, confidence = fraud_model.predict(features)
        
        # Create response
        prediction = FraudPrediction(
            fraud_probability=fraud_probability,
            risk_label=risk_label,
            confidence=confidence,
            features_used=feature_columns,
            model_version=model_version
        )
        
        # Update metrics
        prediction_counter.labels(risk_label=risk_label).inc()
        
        logger.info(
            "Prediction completed",
            employeeId=expense.employeeId,
            fraud_probability=fraud_probability,
            risk_label=risk_label,
            confidence=confidence
        )
        
        return prediction
        
    except HTTPException:
        raise
    except Exception as e:
        logger.error("Prediction request failed", error=str(e))
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail="Internal server error during prediction"
        )

@app.get("/health", response_model=HealthResponse)
async def health_check():
    """Health check endpoint"""
    return HealthResponse(
        status="healthy",
        model_loaded=model is not None,
        timestamp=datetime.utcnow().isoformat()
    )

@app.get("/metrics")
async def metrics():
    """Prometheus metrics endpoint"""
    return Response(generate_latest(), media_type=CONTENT_TYPE_LATEST)

@app.get("/")
async def root():
    """Root endpoint"""
    return {
        "service": "Expense Fraud Detection ML Service",
        "version": "1.0.0",
        "status": "running"
    }

if __name__ == "__main__":
    uvicorn.run(
        "main:app",
        host="0.0.0.0",
        port=8000,
        reload=True,
        log_level="info"
    )
