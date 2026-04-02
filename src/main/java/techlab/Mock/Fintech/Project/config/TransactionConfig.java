package techlab.Mock.Fintech.Project.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
public class TransactionConfig {
    
    /**
     * TransactionTemplate với REQUIRES_NEW propagation
     * Sử dụng để lưu failed transactions trong transaction độc lập
     * Tránh vấn đề self-invocation với @Transactional
     */
    @Bean
    public TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        // Set propagation behavior to REQUIRES_NEW để đảm bảo transaction độc lập
        template.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        // Set isolation level và timeout nếu cần
        template.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
        return template;
    }
}
