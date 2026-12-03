package run.thespot.weft.demo.core

import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module

/** Koin definitions owned by the demo contract module, aggregated by the app module list. */
@Module
@ComponentScan
@Configuration
public class DemoCoreKoinModule
