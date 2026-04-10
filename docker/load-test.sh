#!/bin/bash

# Load Testing Script for Expense Fraud Detection System
# This script simulates high-throughput expense submissions

set -e

API_BASE_URL="http://localhost:8081/api"
CONCURRENT_REQUESTS=50
TOTAL_REQUESTS=1000
DURATION=60  # seconds

echo "🚀 Starting Load Test for Expense Fraud Detection System"
echo "📊 API URL: $API_BASE_URL"
echo "🔄 Concurrent Requests: $CONCURRENT_REQUESTS"
echo "📈 Total Requests: $TOTAL_REQUESTS"
echo "⏱️  Duration: ${DURATION}s"
echo ""

# Check if API is available
echo "🔍 Checking API availability..."
if ! curl -s "$API_BASE_URL/expenses/health" > /dev/null; then
    echo "❌ API is not available. Please ensure services are running."
    exit 1
fi
echo "✅ API is available!"

# Install required tools if not present
if ! command -v hey &> /dev/null; then
    echo "📦 Installing 'hey' load testing tool..."
    go install github.com/rakyll/hey@latest
fi

if ! command -v jq &> /dev/null; then
    echo "📦 Installing 'jq' for JSON processing..."
    if [[ "$OSTYPE" == "darwin"* ]]; then
        brew install jq
    else
        sudo apt-get install -y jq
    fi
fi

# Create sample expense data
echo "📝 Creating sample expense data..."
cat > /tmp/expense_data.json << EOF
{
    "employeeId": "EMP$(shuf -i 1-100 -n 1)",
    "amount": $(shuf -i 1000-200000 -n 1).$(shuf -i 0-99 -n 1),
    "category": "$(echo 'TRAVEL FOOD HOTEL TRANSPORT ENTERTAINMENT OFFICE OTHER' | tr ' ' '\n' | shuf | head -1)",
    "timestamp": "$(date -u +"%Y-%m-%dT%H:%M:%SZ")",
    "description": "Load test expense submission"
}
EOF

echo "📊 Sample expense data:"
cat /tmp/expense_data.json | jq '.'
echo ""

# Function to submit a single expense
submit_expense() {
    local expense_id=$(curl -s -X POST \
        -H "Content-Type: application/json" \
        -d @/tmp/expense_data.json \
        "$API_BASE_URL/expenses" | jq -r '.id // "null"')
    
    if [ "$expense_id" != "null" ]; then
        echo "✅ Expense submitted: $expense_id"
        echo "$expense_id" >> /tmp/successful_expenses.txt
    else
        echo "❌ Failed to submit expense"
    fi
}

# Function to check expense status
check_expense_status() {
    local expense_id=$1
    local status=$(curl -s "$API_BASE_URL/expenses/$expense_id" | jq -r '.status // "null"')
    echo "📋 Expense $expense_id status: $status"
}

# Baseline metrics
echo "📈 Collecting baseline metrics..."
BASELINE_RESPONSE_TIME=$(curl -s -o /dev/null -w "%{time_total}" "$API_BASE_URL/expenses/health")
echo "⏱️  Baseline response time: ${BASELINE_RESPONSE_TIME}s"

# Get initial fraud statistics
echo "📊 Getting initial fraud statistics..."
INITIAL_STATS=$(curl -s "$API_BASE_URL/expenses/statistics?startDate=$(date -u -d '30 days ago' -I +%Y-%m-%dT%H:%M:%SZ)&endDate=$(date -u -I +%Y-%m-%dT%H:%M:%SZ)" | jq '.')
echo "📊 Initial stats: $INITIAL_STATS"

# Start load testing
echo ""
echo "🚀 Starting load test..."
echo "⏰ Started at: $(date)"

# Create background processes for concurrent submissions
for i in $(seq 1 $CONCURRENT_REQUESTS); do
    (
        for j in $(seq 1 $((TOTAL_REQUESTS / CONCURRENT_REQUESTS))); do
            submit_expense
            sleep 0.1
        done
    ) &
done

# Wait for all background processes to complete
wait

echo ""
echo "⏰ Load test completed at: $(date)"

# Count successful submissions
SUCCESSFUL_COUNT=$(wc -l < /tmp/successful_expenses.txt 2>/dev/null || echo 0)
echo "📊 Successful submissions: $SUCCESSFUL_COUNT/$TOTAL_REQUESTS"

# Calculate success rate
SUCCESS_RATE=$(echo "scale=2; $SUCCESSFUL_COUNT * 100 / $TOTAL_REQUESTS" | bc)
echo "📈 Success rate: ${SUCCESS_RATE}%"

# Check processing status
echo ""
echo "🔍 Checking processing status..."
if [ -f /tmp/successful_expenses.txt ]; then
    # Check a few sample expenses
    SAMPLE_EXPENSES=$(head -5 /tmp/successful_expenses.txt)
    for expense_id in $SAMPLE_EXPENSES; do
        check_expense_status "$expense_id"
        sleep 1
    done
fi

# Get final fraud statistics
echo ""
echo "📊 Getting final fraud statistics..."
sleep 10  # Wait for processing to complete
FINAL_STATS=$(curl -s "$API_BASE_URL/expenses/statistics?startDate=$(date -u -d '30 days ago' -I +%Y-%m-%dT%H:%M:%SZ)&endDate=$(date -u -I +%Y-%m-%dT%H:%M:%SZ)" | jq '.')
echo "📊 Final stats: $FINAL_STATS"

# Calculate processing metrics
echo ""
echo "📈 Load Test Results:"
echo "✅ Total Requests: $TOTAL_REQUESTS"
echo "✅ Successful: $SUCCESSFUL_COUNT"
echo "❌ Failed: $((TOTAL_REQUESTS - SUCCESSFUL_COUNT))"
echo "📈 Success Rate: ${SUCCESS_RATE}%"
echo "⏱️  Baseline Response Time: ${BASELINE_RESPONSE_TIME}s"

# Performance analysis with hey
echo ""
echo "🚀 Running performance analysis with hey..."
hey -n $TOTAL_REQUESTS -c $CONCURRENT_REQUESTS -m POST -H "Content-Type: application/json" \
    -d @/tmp/expense_data.json "$API_BASE_URL/expenses" > /tmp/hey_results.txt 2>&1

# Extract performance metrics from hey results
if grep -q "Response time histogram" /tmp/hey_results.txt; then
    AVG_RESPONSE_TIME=$(grep "Average:" /tmp/hey_results.txt | awk '{print $2}')
    P95_RESPONSE_TIME=$(grep "95th percentile:" /tmp/hey_results.txt | awk '{print $3}')
    P99_RESPONSE_TIME=$(grep "99th percentile:" /tmp/hey_results.txt | awk '{print $3}')
    
    echo "📊 Performance Metrics:"
    echo "⏱️  Average Response Time: ${AVG_RESPONSE_TIME}s"
    echo "⏱️  95th Percentile: ${P95_RESPONSE_TIME}s"
    echo "⏱️  99th Percentile: ${P99_RESPONSE_TIME}s"
fi

# System health check
echo ""
echo "🔍 System Health Check:"
API_HEALTH=$(curl -s "$API_BASE_URL/expenses/health" | jq -r '.status // "unknown"')
PROCESSING_HEALTH=$(curl -s "http://localhost:8082/actuator/health" | jq -r '.status // "unknown"')
ML_HEALTH=$(curl -s "http://localhost:8000/health" | jq -r '.status // "unknown"')

echo "🟢 API Service: $API_HEALTH"
echo "🟢 Processing Service: $PROCESSING_HEALTH"
echo "🟢 ML Service: $ML_HEALTH"

# Cleanup
rm -f /tmp/expense_data.json /tmp/successful_expenses.txt /tmp/hey_results.txt

echo ""
echo "🎉 Load test completed!"
echo "📊 Check the logs and monitoring dashboards for detailed metrics."
echo "🔗 Grafana Dashboard: http://localhost:3000 (admin/admin)"
echo "🔗 Prometheus Metrics: http://localhost:9090"
