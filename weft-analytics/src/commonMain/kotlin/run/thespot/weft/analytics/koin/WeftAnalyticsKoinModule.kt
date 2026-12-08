package run.thespot.weft.analytics.koin

import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module

/**
 * Koin module that exposes the analytics contribution from this artifact.
 *
 * Include it in the app graph and the contribution installs [run.thespot.weft.analytics.WeftAnalytics];
 * an app that wires the plugin itself leaves this module out instead of installing twice.
 */
@Module
@ComponentScan
@Configuration
public class WeftAnalyticsKoinModule
