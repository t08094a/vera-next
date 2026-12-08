package de.vera.next.retention.internal.monitor;

import de.vera.next.retention.internal.RetentionCommand;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Switches on the hourly check of the runs in the web application, not in the retention process.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(
    name = RetentionCommand.PROCESS,
    havingValue = "false",
    matchIfMissing = true)
class MonitorScheduling {}
