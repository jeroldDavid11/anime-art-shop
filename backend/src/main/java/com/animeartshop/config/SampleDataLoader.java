package com.animeartshop.config;

import com.animeartshop.service.SampleDataService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * When SAMPLE_DATA=true, fills the shop with test designs and orders right after startup.
 * Safe to run on every start: it only adds sample items that aren't there yet.
 */
@Component
public class SampleDataLoader {
    private static final Logger log = LoggerFactory.getLogger(SampleDataLoader.class);

    private final AppProperties props;
    private final SampleDataService samples;

    public SampleDataLoader(AppProperties props, SampleDataService samples) {
        this.props = props;
        this.samples = samples;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void loadOnStartup() {
        if (!props.sampleData()) return;
        try {
            log.info("SAMPLE_DATA=true: {}", samples.add().message());
        } catch (Exception e) {
            // Never stop the shop from starting because of test data.
            log.error("Could not add sample data", e);
        }
    }
}
