# Expense Fraud Detection System Architecture

## System Overview

The Expense Fraud Detection System is a production-ready, microservice-based application that processes employee expense claims in real-time using a hybrid approach combining rule-based detection and machine learning scoring.

## Architecture Diagram

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   Client App    │    │   Web UI        │    │   Mobile App    │
└─────────┬───────┘    └─────────┬───────┘    └─────────┬───────┘
          │                      │                      │
          └──────────────────────┼──────────────────────┘
                                 │
                    ┌─────────────▼─────────────┐
                    │     API Gateway/LB        │
                    └─────────────┬─────────────┘
                                 │
                    ┌─────────────▼─────────────┐
                    │    API Service (8081)    │
                    │  - Spring Boot 3.x        │
                    │  - PostgreSQL              │
                    │  - Kafka Producer         │
                    └─────────────┬─────────────┘
                                 │
                    ┌─────────────▼─────────────┐
                    │      Kafka Cluster         │
                    │  - Zookeeper (2181)      │
                    │  - Kafka Broker (9092)    │
                    └─────────────┬─────────────┘
                                 │
          ┌────────────────────┼────────────────────┐
          │                    │                    │
┌─────────▼─────────┐ ┌─────────▼─────────┐ ┌─────────▼─────────┐
│ Processing Service │ │   ML Service     │ │ Monitoring Stack   │
│     (8082)       │ │     (8000)       │ │                   │
│ - Drools Rules    │ │ - FastAPI        │ │ - Prometheus      │
│ - ML Integration  │ │ - scikit-learn   │ │ - Grafana        │
│ - Kafka Consumer  │ │ - REST API       │ │ - Metrics        │
└───────────────────┘ └───────────────────┘ └───────────────────┘
          │                    │
          └────────────────────┼────────────────────┘
                                 │
                    ┌─────────────▼─────────────┐
                    │     PostgreSQL DB          │
                    │   - Expenses Table        │
                    │   - Audit Logs           │
                    │   - System Metrics        │
                    └───────────────────────────┘
```

## Component Details

### 1. API Service (Port 8081)
**Technology Stack:**
- Java 17 + Spring Boot 3.x
- PostgreSQL 15+
- Apache Kafka
- Maven

**Responsibilities:**
- REST API endpoints for expense submission
- Request validation and persistence
- Kafka event publishing
- Query APIs for fraud detection results
- Health checks and metrics

**Key Features:**
- Input validation with Jakarta Bean Validation
- Global exception handling
- Kafka producer with exactly-once semantics
- Spring Actuator for monitoring
- Comprehensive logging

### 2. Processing Service (Port 8082)
**Technology Stack:**
- Java 17 + Spring Boot 3.x
- Drools 8.x Rule Engine
- Apache Kafka Consumer
- WebFlux for HTTP client

**Responsibilities:**
- Kafka event consumption
- Drools rule engine execution
- ML service integration
- Fraud decision engine
- Dead letter queue handling

**Key Features:**
- Parallel processing with multiple consumers
- Fault tolerance with retries
- Rule engine hot-reloading
- Comprehensive error handling

### 3. ML Service (Port 8000)
**Technology Stack:**
- Python 3.11 + FastAPI
- scikit-learn 1.3.x
- Prometheus metrics
- Uvicorn ASGI server

**Responsibilities:**
- Machine learning model inference
- Feature extraction and preprocessing
- REST API for predictions
- Health checks and metrics

**Key Features:**
- Isolation Forest for anomaly detection
- Feature engineering pipeline
- Automatic model training
- Prometheus metrics integration
- Structured logging

### 4. Infrastructure Components

#### PostgreSQL Database
- Primary data store for expenses
- Audit logging
- System metrics storage
- Optimized indexes for performance

#### Apache Kafka
- Event streaming backbone
- Decoupled architecture
- Scalable processing
- Dead letter queues

#### Monitoring Stack
- **Prometheus**: Metrics collection
- **Grafana**: Visualization dashboards
- **Custom Metrics**: Business KPIs

## Data Flow

### 1. Expense Submission Flow
```
Client → API Service → PostgreSQL → Kafka Topic (expense-events)
                                      ↓
                              Processing Service → Drools Rules
                                      ↓
                              ML Service → ML Prediction
                                      ↓
                              Decision Engine → Combined Score
                                      ↓
                              PostgreSQL Update → Final Result
```

### 2. Fraud Detection Pipeline
1. **Event Ingestion**: Kafka consumer receives expense events
2. **Rule Engine**: Drools applies 16+ fraud detection rules
3. **ML Scoring**: Python service provides probability score
4. **Decision Engine**: Combines results (60% rules, 40% ML)
5. **Persistence**: Updates expense with fraud analysis
6. **Notification**: Publishes completion event

### 3. Rule Categories
- **Amount-based**: High/very high thresholds
- **Time-based**: Weekend, late-night submissions
- **Category-based**: Industry-specific limits
- **Pattern-based**: Suspicious combinations
- **Behavioral**: Employee spending patterns

## Scalability Architecture

### Horizontal Scaling
- **API Service**: Load balancer + multiple instances
- **Processing Service**: Kafka partitions + consumer groups
- **ML Service**: Load balancer + multiple instances

### Data Partitioning
- **Kafka Topics**: Partitioned by employee ID
- **Database**: Employee-based sharding strategy
- **Processing**: Parallel consumer instances

### Performance Optimizations
- **Connection Pooling**: HikariCP for database
- **Batch Processing**: Kafka consumer groups
- **Caching**: Rule engine session caching
- **Async Processing**: Non-blocking I/O

## Security Considerations

### Application Security
- Input validation and sanitization
- Rate limiting on API endpoints
- SQL injection prevention
- XSS protection

### Infrastructure Security
- Encrypted database connections
- Kafka SSL/TLS configuration
- Network segmentation
- Secrets management

### Data Protection
- PII handling compliance
- Audit logging
- Data retention policies
- Access control

## Monitoring & Observability

### Application Metrics
- Request/response times
- Error rates and types
- Processing throughput
- Resource utilization

### Business Metrics
- Fraud detection rate
- False positive/negative rates
- Processing latency
- Manual review reduction

### Infrastructure Monitoring
- Service health checks
- Database performance
- Kafka consumer lag
- System resource usage

## Deployment Architecture

### Container Strategy
- **Multi-stage Docker builds**
- **Non-root user execution**
- **Health checks**
- **Resource limits**

### Orchestration
- **Docker Compose** for development
- **Kubernetes** for production
- **Helm charts** for deployment
- **GitOps** for updates

### Environment Management
- **Development**: Local Docker Compose
- **Staging**: Kubernetes cluster
- **Production**: Multi-AZ deployment

## Disaster Recovery

### High Availability
- **Multi-instance deployment**
- **Database replication**
- **Kafka cluster replication**
- **Load balancer failover**

### Backup Strategy
- **Database snapshots**
- **Configuration backups**
- **Model versioning**
- **Log aggregation**

### Recovery Procedures
- **Automated failover**
- **Manual override capabilities**
- **Data restoration**
- **Service restart procedures`

## Performance Benchmarks

### Target Metrics
- **Throughput**: 5,000+ expenses/day
- **Latency**: < 3 seconds average
- **Availability**: 99.9% uptime
- **Accuracy**: 91% detection rate

### Load Testing
- **Concurrent users**: 100+
- **Peak load**: 1,000 requests/minute
- **Stress testing**: 2x expected load
- **Endurance testing**: 24-hour runs

## Future Enhancements

### Advanced ML Models
- **Deep learning** for pattern detection
- **Ensemble models** for better accuracy
- **Real-time training** capabilities
- **Explainable AI** integration

### Extended Features
- **Mobile app** for expense submission
- **Workflow automation** for reviews
- **Integration APIs** for ERP systems
- **Advanced analytics** dashboard

### Infrastructure Improvements
- **Microservice mesh** (Istio)
- **Service discovery** (Consul)
- **Distributed tracing** (Jaeger)
- **Chaos engineering** practices
