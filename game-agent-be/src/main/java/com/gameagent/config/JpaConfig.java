package com.gameagent.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import jakarta.persistence.EntityManagerFactory;

import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * JPA 事务管理器配置
 * 当 JPA 与 MongoDB 共存时，必须显式声明 @Primary transactionManager，
 * 否则 @Transactional 注解无法找到 JPA 事务管理器。
 */
@Configuration
@EnableTransactionManagement
@EnableJpaAuditing
public class JpaConfig {

    @Bean
    @Primary
    public PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
        return new JpaTransactionManager(entityManagerFactory);
    }
}
