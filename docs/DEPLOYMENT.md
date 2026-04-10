# Deployment Guide

## Prerequisites

### System Requirements
- **Docker**: 20.10+ and Docker Compose 2.0+
- **Memory**: Minimum 8GB RAM (16GB recommended)
- **Storage**: Minimum 20GB free space
- **Network**: Internet connection for image downloads

### Development Environment Setup
```bash
# Clone repository
git clone https://github.com/Anusha0501/expense-fraud-detector.git
cd expense-fraud-detector

# Make scripts executable
chmod +x scripts/deploy.sh
chmod +x docker/load-test.sh

# Copy environment file (optional)
cp .env.example .env
```

## Quick Start

### Development Deployment
```bash
# Deploy all services
./scripts/deploy.sh dev

# Or using Docker Compose directly
docker-compose up -d

# Check service status
docker-compose ps
```

### Production Deployment
```bash
# Deploy to production
./scripts/deploy.sh prod

# Or with production compose file
docker-compose -f docker-compose.prod.yml up -d
```

## Service URLs

### Development Environment
- **API Service**: http://localhost:8081/api
- **Processing Service**: http://localhost:8082
- **ML Service**: http://localhost:8000
- **Grafana Dashboard**: http://localhost:3000 (admin/admin)
- **Prometheus**: http://localhost:9090
- **Kafka UI**: http://localhost:8080

### API Documentation
- **Swagger UI**: http://localhost:8081/api/swagger-ui.html
- **ML API Docs**: http://localhost:8000/docs
- **OpenAPI Spec**: http://localhost:8081/api/v3/api-docs

## Configuration

### Environment Variables
Create a `.env` file in the project root:

```bash
# Database Configuration
DATABASE_URL=jdbc:postgresql://localhost:5432/expense_fraud_db
DATABASE_USERNAME=postgres
DATABASE_PASSWORD=postgres

# Kafka Configuration
KAFKA_BOOTSTRAP_SERVERS=localhost:9092

# ML Service Configuration
ML_SERVICE_URL=http://localhost:8000

# Application Configuration
SPRING_PROFILES_ACTIVE=dev
LOG_LEVEL=INFO
```

### Service-Specific Configuration

#### API Service (api-service/src/main/resources/application.yml)
```yaml
spring:
  datasource:
    url: ${DATABASE_URL}
    username: ${DATABASE_USERNAME}
    password: ${DATABASE_PASSWORD}
  
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS}

app:
  fraud-detection:
    ml-service-url: ${ML_SERVICE_URL}
```

#### Processing Service (processing-service/src/main/resources/application.yml)
```yaml
spring:
  kafka:
    consumer:
      group-id: expense-processing-group

app:
  fraud-detection:
    high-risk-threshold: 0.7
    medium-risk-threshold: 0.4
```

#### ML Service (ml-service/app/main.py)
```python
# Environment variables
DATABASE_URL = os.getenv("DATABASE_URL", "postgresql://localhost:5432/expense_fraud_db")
MODEL_PATH = os.getenv("MODEL_PATH", "models/fraud_model.pkl")
LOG_LEVEL = os.getenv("LOG_LEVEL", "INFO")
```

## Database Setup

### PostgreSQL Initialization
The database is automatically initialized with:
- Required tables and indexes
- Sample data for testing
- Audit logging tables
- Performance optimization indexes

### Manual Database Setup (if needed)
```bash
# Connect to PostgreSQL
docker exec -it expense-postgres psql -U postgres -d expense_fraud_db

# Run initialization script
psql -U postgres -d expense_fraud_db -f docker/init-db.sql
```

## Kafka Setup

### Topic Configuration
Topics are automatically created with:
- **expense-events**: 3 partitions, replication factor 1
- **fraud-analysis-events**: 3 partitions, replication factor 1
- **expense-dlq**: Dead letter queue for failed messages

### Manual Kafka Setup (if needed)
```bash
# Access Kafka container
docker exec -it expense-kafka bash

# Create topics
kafka-topics --create --topic expense-events --bootstrap-server localhost:9092 --partitions 3 --replication-factor 1
kafka-topics --create --topic fraud-analysis-events --bootstrap-server localhost:9092 --partitions 3 --replication-factor 1
kafka-topics --create --topic expense-dlq --bootstrap-server localhost:9092 --partitions 3 --replication-factor 1

# List topics
kafka-topics --list --bootstrap-server localhost:9092
```

## Monitoring Setup

### Grafana Dashboards
1. Access Grafana: http://localhost:3000
2. Login with admin/admin
3. Import dashboard from `docker/grafana/provisioning/dashboards/`
4. Configure Prometheus data source

### Prometheus Metrics
Access metrics at:
- API Service: http://localhost:8081/api/actuator/prometheus
- Processing Service: http://localhost:8082/actuator/prometheus
- ML Service: http://localhost:8000/metrics

### Custom Metrics
The system exposes custom metrics:
- `fraud_detections_total`: Total fraud detections
- `processing_duration_seconds`: Processing time histogram
- `ml_predictions_total`: ML prediction count
- `rule_engine_executions_total`: Rule executions

## Health Checks

### Service Health Endpoints
```bash
# API Service
curl http://localhost:8081/api/actuator/health

# Processing Service
curl http://localhost:8082/actuator/health

# ML Service
curl http://localhost:8000/health
```

### Database Health
```bash
# Check PostgreSQL
docker exec expense-postgres pg_isready -U postgres

# Check connection
docker exec -it expense-postgres psql -U postgres -c "SELECT 1;"
```

### Kafka Health
```bash
# Check Kafka
docker exec expense-kafka kafka-broker-api-versions --bootstrap-server localhost:9092

# Check Zookeeper
docker exec expense-zookeeper zkCli.sh -server localhost:2181 ls /
```

## Scaling

### Horizontal Scaling
```bash
# Scale processing service
docker-compose up -d --scale processing-service=3

# Scale ML service
docker-compose up -d --scale ml-service=2

# Scale API service (with load balancer)
docker-compose up -d --scale api-service=2
```

### Resource Limits
Configure resource limits in `docker-compose.yml`:

```yaml
services:
  api-service:
    deploy:
      resources:
        limits:
          cpus: '1.0'
          memory: 1G
        reservations:
          cpus: '0.5'
          memory: 512M
```

## Troubleshooting

### Common Issues

#### Service Won't Start
```bash
# Check logs
docker-compose logs api-service
docker-compose logs processing-service
docker-compose logs ml-service

# Check port conflicts
netstat -tulpn | grep :808
```

#### Database Connection Issues
```bash
# Check database is running
docker ps | grep postgres

# Test connection
docker exec -it expense-postgres psql -U postgres -d expense_fraud_db

# Check logs
docker logs expense-postgres
```

#### Kafka Issues
```bash
# Check Kafka logs
docker logs expense-kafka

# Check Zookeeper
docker logs expense-zookeeper

# Test connectivity
docker exec expense-kafka kafka-topics --list --bootstrap-server localhost:9092
```

#### Memory Issues
```bash
# Check resource usage
docker stats

# Increase memory limits
export JAVA_OPTS="-Xmx2g -Xms1g"
```

### Performance Tuning

#### Database Optimization
```sql
-- Check slow queries
SELECT query, mean_time, calls 
FROM pg_stat_statements 
ORDER BY mean_time DESC 
LIMIT 10;

-- Analyze table statistics
ANALYZE expenses;

-- Check index usage
SELECT schemaname, tablename, indexname, idx_scan, idx_tup_read 
FROM pg_stat_user_indexes 
ORDER BY idx_scan DESC;
```

#### Kafka Optimization
```bash
# Monitor consumer lag
kafka-consumer-groups --bootstrap-server localhost:9092 --describe --group expense-processing-group

# Check topic throughput
kafka-run-class.sh kafka.tools.GetOffsetShell --broker-list localhost:9092 --topic expense-events
```

## Backup and Recovery

### Database Backup
```bash
# Create backup
docker exec expense-postgres pg_dump -U postgres expense_fraud_db > backup.sql

# Restore backup
docker exec -i expense-postgres psql -U postgres expense_fraud_db < backup.sql
```

### Configuration Backup
```bash
# Backup configurations
tar -czf config-backup.tar.gz \
  api-service/src/main/resources/application.yml \
  processing-service/src/main/resources/application.yml \
  ml-service/app/main.py \
  docker-compose.yml
```

### Model Backup
```bash
# Backup ML model
docker cp expense-ml-service:/app/models ./model-backup/
```

## Security Considerations

### Production Security
1. **Change default passwords** in production
2. **Use HTTPS** with SSL certificates
3. **Configure firewalls** to restrict access
4. **Enable authentication** for monitoring tools
5. **Use secrets management** for sensitive data

### Network Security
```yaml
# Example Docker network configuration
networks:
  expense-network:
    driver: bridge
    ipam:
      config:
        - subnet: 172.20.0.0/16
          gateway: 172.20.0.1
```

### Environment Variables
```bash
# Use secrets in production
export DATABASE_PASSWORD=$(aws secretsmanager get-secret-value --secret-id db-password)
export KAFKA_SSL_PASSWORD=$(vault kv get -field=password kafka/ssl)
```

## Maintenance

### Rolling Updates
```bash
# Update services without downtime
docker-compose up -d --no-deps api-service
docker-compose up -d --no-deps processing-service
docker-compose up -d --no-deps ml-service
```

### Log Management
```bash
# Rotate logs
docker-compose logs --tail=1000 > recent-logs.log

# Clean up old logs
docker system prune --volumes
```

### Performance Monitoring
```bash
# Monitor resource usage
watch docker stats

# Check service health
watch -n 5 'curl -s http://localhost:8081/api/actuator/health'
```

## Support

### Getting Help
1. Check logs for error messages
2. Review troubleshooting section
3. Check GitHub issues
4. Contact support team

### Debug Information
```bash
# Collect debug information
docker-compose version
docker version
uname -a
free -h
df -h

# Export system info
docker-compose config > system-config.yml
docker inspect $(docker ps -q) > container-info.json
```
