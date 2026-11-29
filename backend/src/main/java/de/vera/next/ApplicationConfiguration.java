package de.vera.next;

import com.mongodb.ReadConcern;
import com.mongodb.TransactionOptions;
import com.mongodb.WriteConcern;
import java.time.Clock;
import org.springframework.boot.mongodb.autoconfigure.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;

/**
 * Configuration shared by all modules: time source and transactions (research R8).
 *
 * <p>Business changes and their change log entries are written in one MongoDB transaction with
 * write concern {@code majority}, so a confirmed change is not lost when the primary changes.
 */
@Configuration(proxyBeanMethods = false)
public class ApplicationConfiguration {

  /**
   * Time source of the application; tests replace it with an adjustable clock.
   *
   * @return the system clock in UTC
   */
  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }

  /**
   * Read and write concern {@code majority} for every connection.
   *
   * @return the customizer of the MongoDB client settings
   */
  @Bean
  MongoClientSettingsBuilderCustomizer majorityConcern() {
    return settings ->
        settings.writeConcern(WriteConcern.MAJORITY).readConcern(ReadConcern.MAJORITY);
  }

  /**
   * Transaction manager for MongoDB transactions.
   *
   * @param databaseFactory the database factory of Spring Data
   * @return the transaction manager
   */
  @Bean
  MongoTransactionManager transactionManager(MongoDatabaseFactory databaseFactory) {
    return new MongoTransactionManager(
        databaseFactory,
        TransactionOptions.builder()
            .writeConcern(WriteConcern.MAJORITY)
            .readConcern(ReadConcern.MAJORITY)
            .build());
  }
}
