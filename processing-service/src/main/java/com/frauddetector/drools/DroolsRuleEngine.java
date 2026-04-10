package com.frauddetector.drools;

import org.kie.api.KieServices;
import org.kie.api.builder.KieBuilder;
import org.kie.api.builder.KieFileSystem;
import org.kie.api.builder.KieModule;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;

@Service
public class DroolsRuleEngine {

    private static final Logger logger = LoggerFactory.getLogger(DroolsRuleEngine.class);

    private KieContainer kieContainer;
    private KieSession kieSession;

    @Value("${app.drools.rules-file:classpath:rules/fraud-detection-rules.drl}")
    private String rulesFile;

    @Value("${app.drools.session-name:fraud-detection-session}")
    private String sessionName;

    @PostConstruct
    public void initialize() {
        try {
            logger.info("Initializing Drools rule engine");
            
            KieServices kieServices = KieServices.Factory.get();
            KieFileSystem kieFileSystem = kieServices.newKieFileSystem();
            
            // Load rules file
            loadRulesFile(kieFileSystem, kieServices);
            
            // Build KieContainer
            KieBuilder kieBuilder = kieServices.newKieBuilder(kieFileSystem);
            kieBuilder.buildAll();
            
            if (kieBuilder.getResults().hasMessages(org.kie.api.builder.Message.Level.ERROR)) {
                logger.error("Drools compilation errors: {}", kieBuilder.getResults());
                throw new RuntimeException("Drools rule compilation failed");
            }
            
            KieModule kieModule = kieBuilder.getKieModule();
            kieContainer = kieServices.newKieContainer(kieModule.getReleaseId());
            
            // Create KieSession
            kieSession = kieContainer.newKieSession(sessionName);
            
            logger.info("Drools rule engine initialized successfully");
            
        } catch (Exception e) {
            logger.error("Failed to initialize Drools rule engine", e);
            throw new RuntimeException("Drools initialization failed", e);
        }
    }

    private void loadRulesFile(KieFileSystem kieFileSystem, KieServices kieServices) throws IOException {
        try (InputStream rulesStream = getClass().getClassLoader()
                .getResourceAsStream("rules/fraud-detection-rules.drl")) {
            
            if (rulesStream == null) {
                throw new RuntimeException("Drools rules file not found: rules/fraud-detection-rules.drl");
            }
            
            String rulesContent = new String(rulesStream.readAllBytes());
            kieFileSystem.write("src/main/resources/rules/fraud-detection-rules.drl", 
                               kieServices.getResources().newByteArrayResource(rulesContent.getBytes()));
            
            logger.info("Drools rules file loaded successfully");
            
        } catch (IOException e) {
            logger.error("Failed to load Drools rules file", e);
            throw e;
        }
    }

    /**
     * Apply fraud detection rules to expense fact
     */
    public void applyRules(ExpenseFact expenseFact) {
        try {
            logger.debug("Applying Drools rules to expense: {}", expenseFact.getExpenseId());
            
            // Create new session for thread safety
            KieSession session = kieContainer.newKieSession(sessionName);
            
            try {
                // Insert facts
                session.insert(expenseFact);
                
                // Fire rules
                int rulesFired = session.fireAllRules();
                
                logger.debug("Drools rules fired: {} for expense: {}", rulesFired, expenseFact.getExpenseId());
                
                if (rulesFired > 0) {
                    logger.info("Fraud detection rules triggered - Flags: {}, Score: {} for expense: {}", 
                               expenseFact.getRuleResult().getFlags(), 
                               expenseFact.getRuleResult().getScore(),
                               expenseFact.getExpenseId());
                }
                
            } finally {
                session.dispose();
            }
            
        } catch (Exception e) {
            logger.error("Error applying Drools rules for expense: {}", expenseFact.getExpenseId(), e);
            throw new RuntimeException("Rule engine execution failed", e);
        }
    }

    /**
     * Get rule statistics
     */
    public RuleEngineStats getStats() {
        return new RuleEngineStats(
            kieContainer.getKieBase().getKiePackages().size(),
            kieContainer.getKieBase().getKiePackages().stream()
                .mapToInt(pkg -> pkg.getRules().size())
                .sum()
        );
    }

    /**
     * Reload rules (useful for rule updates)
     */
    public synchronized void reloadRules() {
        try {
            logger.info("Reloading Drools rules");
            
            if (kieSession != null) {
                kieSession.dispose();
            }
            
            initialize();
            
            logger.info("Drools rules reloaded successfully");
            
        } catch (Exception e) {
            logger.error("Failed to reload Drools rules", e);
            throw new RuntimeException("Rule reload failed", e);
        }
    }

    // Statistics class
    public static class RuleEngineStats {
        private final int packageCount;
        private final int ruleCount;

        public RuleEngineStats(int packageCount, int ruleCount) {
            this.packageCount = packageCount;
            this.ruleCount = ruleCount;
        }

        public int getPackageCount() { return packageCount; }
        public int getRuleCount() { return ruleCount; }

        @Override
        public String toString() {
            return "RuleEngineStats{" +
                    "packageCount=" + packageCount +
                    ", ruleCount=" + ruleCount +
                    '}';
        }
    }
}
