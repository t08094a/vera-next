package de.vera.next.mandate.internal;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Enables the scheduled archiving run of {@link ArchivingJob} (FR-065, research R18). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class MandateScheduling {}
