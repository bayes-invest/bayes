package bayes.module.collector.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({CollectorPollProperties.class, CollectorRoundProperties.class})
public class CollectorConfig {
}
