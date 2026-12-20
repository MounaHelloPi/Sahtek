package com.sahtek.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Tâches planifiées (battement du flux SSE de la vitrine). */
@Configuration
@EnableScheduling
public class SchedulingConfig {}
