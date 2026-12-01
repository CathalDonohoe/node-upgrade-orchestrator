package com.cathaldonohoe.orchestrator.simulation;

import java.util.Random;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SimulationConfig {

    /**
     * java.util.Random rather than RandomGenerator.getDefault(): the default
     * algorithm lives in the optional jdk.random module, which slim JRE
     * images (like the runtime image in our Dockerfile) leave out. Random is
     * in java.base and is thread-safe, which matters because job workers run
     * concurrently.
     */
    @Bean
    RandomGenerator randomGenerator() {
        return new Random();
    }
}