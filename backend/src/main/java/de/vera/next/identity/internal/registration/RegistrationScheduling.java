package de.vera.next.identity.internal.registration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Enables the hourly run of {@link RegistrationExpiryJob} (002 research R8). */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "vera.registration-expiry.enabled", matchIfMissing = true)
@EnableScheduling
class RegistrationScheduling {}
