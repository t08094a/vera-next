package de.vera.next.reference.internal;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Registers the settings of the reference values and enables their monthly fetch (014 R9). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ReferenceProperties.class)
@EnableScheduling
class ReferenceConfiguration {}
