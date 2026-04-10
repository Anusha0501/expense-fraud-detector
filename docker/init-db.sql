-- Initialize PostgreSQL database for Expense Fraud Detection System

-- Create database if it doesn't exist
-- This is handled by Docker environment variables

-- Create indexes for better performance
CREATE INDEX IF NOT EXISTS idx_expenses_employee_id ON expenses(employee_id);
CREATE INDEX IF NOT EXISTS idx_expenses_timestamp ON expenses(timestamp);
CREATE INDEX IF NOT EXISTS idx_expenses_status ON expenses(status);
CREATE INDEX IF NOT EXISTS idx_expenses_risk_level ON expenses(risk_level);
CREATE INDEX IF NOT EXISTS idx_expenses_decision ON expenses(decision);
CREATE INDEX IF NOT EXISTS idx_expenses_category ON expenses(category);
CREATE INDEX IF NOT EXISTS idx_expenses_created_at ON expenses(created_at);
CREATE INDEX IF NOT EXISTS idx_expenses_processed_at ON expenses(processed_at);

-- Composite indexes for common queries
CREATE INDEX IF NOT EXISTS idx_expenses_employee_timestamp ON expenses(employee_id, timestamp);
CREATE INDEX IF NOT EXISTS idx_expenses_status_created ON expenses(status, created_at);
CREATE INDEX IF NOT EXISTS idx_expenses_risk_decision ON expenses(risk_level, decision);

-- Grant permissions
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO postgres;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO postgres;

-- Create table for monitoring and audit logs
CREATE TABLE IF NOT EXISTS audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    expense_id UUID REFERENCES expenses(id),
    action VARCHAR(50) NOT NULL,
    old_values JSONB,
    new_values JSONB,
    user_id VARCHAR(100),
    timestamp TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    ip_address INET
);

CREATE INDEX IF NOT EXISTS idx_audit_logs_expense_id ON audit_logs(expense_id);
CREATE INDEX IF NOT EXISTS idx_audit_logs_timestamp ON audit_logs(timestamp);

-- Create table for system metrics
CREATE TABLE IF NOT EXISTS system_metrics (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    metric_name VARCHAR(100) NOT NULL,
    metric_value DECIMAL(15,4),
    metric_unit VARCHAR(20),
    timestamp TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    service_name VARCHAR(50) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_system_metrics_name_timestamp ON system_metrics(metric_name, timestamp);

-- Insert sample data for testing (optional)
INSERT INTO expenses (employee_id, amount, category, timestamp, description, status) VALUES
('EMP001', 25000.00, 'TRAVEL', '2024-01-15 10:30:00', 'Business trip to Mumbai', 'PENDING'),
('EMP002', 1500.00, 'FOOD', '2024-01-15 12:45:00', 'Team lunch meeting', 'PENDING'),
('EMP001', 75000.00, 'TRAVEL', '2024-01-16 09:15:00', 'International conference travel', 'PENDING'),
('EMP003', 8000.00, 'HOTEL', '2024-01-16 18:30:00', 'Hotel accommodation', 'PENDING'),
('EMP002', 600000.00, 'TRAVEL', '2024-01-17 14:20:00', 'Emergency business travel', 'PENDING')
ON CONFLICT DO NOTHING;

-- Create view for fraud statistics
CREATE OR REPLACE VIEW fraud_statistics AS
SELECT 
    DATE_TRUNC('day', timestamp) as date,
    COUNT(*) as total_expenses,
    COUNT(CASE WHEN decision = 'REVIEW' THEN 1 END) as review_count,
    COUNT(CASE WHEN decision = 'REJECT' THEN 1 END) as reject_count,
    COUNT(CASE WHEN risk_level = 'HIGH' THEN 1 END) as high_risk_count,
    AVG(fraud_score) as avg_fraud_score,
    SUM(amount) as total_amount
FROM expenses 
WHERE timestamp >= CURRENT_DATE - INTERVAL '30 days'
GROUP BY DATE_TRUNC('day', timestamp)
ORDER BY date DESC;

-- Create function to get employee spending patterns
CREATE OR REPLACE FUNCTION get_employee_spending_pattern(
    p_employee_id VARCHAR(20),
    p_days_back INTEGER DEFAULT 30
) RETURNS TABLE (
    category VARCHAR(20),
    total_amount DECIMAL(12,2),
    expense_count BIGINT,
    avg_amount DECIMAL(12,2),
    max_amount DECIMAL(12,2)
) AS $$
BEGIN
    RETURN QUERY
    SELECT 
        category,
        SUM(amount) as total_amount,
        COUNT(*) as expense_count,
        AVG(amount) as avg_amount,
        MAX(amount) as max_amount
    FROM expenses 
    WHERE employee_id = p_employee_id 
    AND timestamp >= CURRENT_DATE - INTERVAL '1 day' * p_days_back
    GROUP BY category
    ORDER BY total_amount DESC;
END;
$$ LANGUAGE plpgsql;
