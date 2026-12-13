package com.iran.notify;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on @Scheduled jobs and the Firebase settings. */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(FcmProperties.class)
public class NotifyConfig {
}
