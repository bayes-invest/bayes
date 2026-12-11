package bayes.app.server.config;

import bayes.domain.stats.TypeStatLookup;
import bayes.domain.stats.port.TypeStatQuery;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class StatsLookupConfig {

    @Bean
    public TypeStatLookup typeStatLookup(TypeStatQuery query) {
        return new TypeStatLookup(query);
    }
}
