#!/bin/bash

# Deployment Script for Expense Fraud Detection System
# This script handles deployment to different environments

set -e

# Configuration
ENVIRONMENT=${1:-dev}
COMPOSE_FILE="docker-compose.yml"
COMPOSE_PROD_FILE="docker-compose.prod.yml"

echo "🚀 Deploying Expense Fraud Detection System"
echo "🌍 Environment: $ENVIRONMENT"
echo ""

# Function to check dependencies
check_dependencies() {
    echo "🔍 Checking dependencies..."
    
    if ! command -v docker &> /dev/null; then
        echo "❌ Docker is not installed. Please install Docker first."
        exit 1
    fi
    
    if ! command -v docker-compose &> /dev/null; then
        echo "❌ Docker Compose is not installed. Please install Docker Compose first."
        exit 1
    fi
    
    echo "✅ Dependencies verified"
}

# Function to setup environment
setup_environment() {
    echo "⚙️ Setting up environment: $ENVIRONMENT"
    
    case $ENVIRONMENT in
        "dev")
            export COMPOSE_FILE="docker-compose.yml"
            export SPRING_PROFILES_ACTIVE="dev"
            ;;
        "prod")
            export COMPOSE_FILE="docker-compose.prod.yml"
            export SPRING_PROFILES_ACTIVE="prod"
            ;;
        "test")
            export COMPOSE_FILE="docker-compose.test.yml"
            export SPRING_PROFILES_ACTIVE="test"
            ;;
        *)
            echo "❌ Unknown environment: $ENVIRONMENT. Use dev, prod, or test."
            exit 1
            ;;
    esac
    
    echo "✅ Environment configured"
}

# Function to cleanup existing containers
cleanup() {
    echo "🧹 Cleaning up existing containers..."
    
    if docker-compose -f $COMPOSE_FILE ps | grep -q "Up"; then
        echo "🛑 Stopping existing containers..."
        docker-compose -f $COMPOSE_FILE down
    fi
    
    # Remove orphaned containers
    docker container prune -f
    
    # Remove unused images
    docker image prune -f
    
    echo "✅ Cleanup completed"
}

# Function to build and start services
deploy_services() {
    echo "🏗️ Building and starting services..."
    
    # Build images
    echo "📦 Building Docker images..."
    docker-compose -f $COMPOSE_FILE build --no-cache
    
    # Start services
    echo "🚀 Starting services..."
    docker-compose -f $COMPOSE_FILE up -d
    
    echo "✅ Services deployed"
}

# Function to wait for services to be healthy
wait_for_health() {
    echo "⏳ Waiting for services to be healthy..."
    
    local max_attempts=60
    local attempt=0
    
    while [ $attempt -lt $max_attempts ]; do
        echo "🔍 Health check attempt $((attempt + 1))/$max_attempts"
        
        # Check API service
        if curl -s http://localhost:8081/api/actuator/health > /dev/null 2>&1; then
            echo "✅ API Service is healthy"
            API_HEALTHY=true
        else
            API_HEALTHY=false
        fi
        
        # Check Processing service
        if curl -s http://localhost:8082/actuator/health > /dev/null 2>&1; then
            echo "✅ Processing Service is healthy"
            PROCESSING_HEALTHY=true
        else
            PROCESSING_HEALTHY=false
        fi
        
        # Check ML service
        if curl -s http://localhost:8000/health > /dev/null 2>&1; then
            echo "✅ ML Service is healthy"
            ML_HEALTHY=true
        else
            ML_HEALTHY=false
        fi
        
        if [ "$API_HEALTHY" = true ] && [ "$PROCESSING_HEALTHY" = true ] && [ "$ML_HEALTHY" = true ]; then
            echo "🎉 All services are healthy!"
            break
        fi
        
        sleep 5
        attempt=$((attempt + 1))
    done
    
    if [ $attempt -eq $max_attempts ]; then
        echo "❌ Services failed to become healthy within timeout"
        echo "📊 Service Status:"
        echo "   API: $API_HEALTHY"
        echo "   Processing: $PROCESSING_HEALTHY"
        echo "   ML: $ML_HEALTHY"
        exit 1
    fi
}

# Function to run smoke tests
run_smoke_tests() {
    echo "🧪 Running smoke tests..."
    
    # Test API endpoint
    echo "🔍 Testing API endpoint..."
    API_RESPONSE=$(curl -s -w "%{http_code}" -o /dev/null http://localhost:8081/api/expenses/health)
    if [ "$API_RESPONSE" = "200" ]; then
        echo "✅ API health check passed"
    else
        echo "❌ API health check failed: $API_RESPONSE"
        exit 1
    fi
    
    # Test ML service
    echo "🔍 Testing ML service..."
    ML_RESPONSE=$(curl -s -w "%{http_code}" -o /dev/null http://localhost:8000/health)
    if [ "$ML_RESPONSE" = "200" ]; then
        echo "✅ ML service health check passed"
    else
        echo "❌ ML service health check failed: $ML_RESPONSE"
        exit 1
    fi
    
    # Submit test expense
    echo "🔍 Testing expense submission..."
    TEST_EXPENSE='{
        "employeeId": "TEST001",
        "amount": 15000.00,
        "category": "TRAVEL",
        "timestamp": "'$(date -u +"%Y-%m-%dT%H:%M:%SZ")'",
        "description": "Test expense submission"
    }'
    
    SUBMIT_RESPONSE=$(curl -s -w "%{http_code}" -o /dev/null \
        -X POST \
        -H "Content-Type: application/json" \
        -d "$TEST_EXPENSE" \
        http://localhost:8081/api/expenses)
    
    if [ "$SUBMIT_RESPONSE" = "201" ]; then
        echo "✅ Expense submission test passed"
    else
        echo "❌ Expense submission test failed: $SUBMIT_RESPONSE"
        exit 1
    fi
    
    echo "✅ All smoke tests passed!"
}

# Function to show deployment info
show_deployment_info() {
    echo ""
    echo "🎉 Deployment completed successfully!"
    echo ""
    echo "📊 Service URLs:"
    echo "   🟢 API Service: http://localhost:8081/api"
    echo "   🟢 Processing Service: http://localhost:8082"
    echo "   🟢 ML Service: http://localhost:8000"
    echo ""
    echo "📊 Monitoring:"
    echo "   📈 Grafana Dashboard: http://localhost:3000 (admin/admin)"
    echo "   📊 Prometheus Metrics: http://localhost:9090"
    echo "   📋 Kafka UI: http://localhost:8080"
    echo ""
    echo "📚 API Documentation:"
    echo "   📖 Swagger UI: http://localhost:8081/api/swagger-ui.html"
    echo "   📖 ML Docs: http://localhost:8000/docs"
    echo ""
    echo "🔧 Management:"
    echo "   📊 API Health: http://localhost:8081/api/actuator/health"
    echo "   📊 Processing Health: http://localhost:8082/actuator/health"
    echo "   📊 ML Health: http://localhost:8000/health"
    echo ""
    echo "📝 Logs:"
    echo "   📋 API Logs: docker-compose -f $COMPOSE_FILE logs -f api-service"
    echo "   📋 Processing Logs: docker-compose -f $COMPOSE_FILE logs -f processing-service"
    echo "   📋 ML Logs: docker-compose -f $COMPOSE_FILE logs -f ml-service"
}

# Main deployment flow
main() {
    echo "🚀 Starting deployment process..."
    
    check_dependencies
    setup_environment
    cleanup
    deploy_services
    wait_for_health
    run_smoke_tests
    show_deployment_info
    
    echo "🎉 Deployment completed successfully!"
}

# Handle script arguments
case "${1:-}" in
    "stop")
        echo "🛑 Stopping services..."
        docker-compose -f $COMPOSE_FILE down
        ;;
    "restart")
        echo "🔄 Restarting services..."
        docker-compose -f $COMPOSE_FILE restart
        ;;
    "logs")
        echo "📋 Showing logs..."
        docker-compose -f $COMPOSE_FILE logs -f
        ;;
    "status")
        echo "📊 Service status:"
        docker-compose -f $COMPOSE_FILE ps
        ;;
    "clean")
        echo "🧹 Cleaning up..."
        docker-compose -f $COMPOSE_FILE down -v --remove-orphans
        docker system prune -f
        ;;
    *)
        main
        ;;
esac
