package de.vera.next.banking.internal;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Registers the settings of the bank sort code directory and enables its scheduled tasks: choosing
 * the version in use, the daily download and the expiry warning (007 research R4, R9).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(BankingProperties.class)
@EnableScheduling
class BankingConfiguration {}
