package run.thespot.weft.game.unity.koin

import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module

/** Koin module that exposes this artifact's Weft contribution. */
@Module
@ComponentScan
@Configuration
public class UnityGameKoinModule
