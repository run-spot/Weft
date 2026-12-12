package run.thespot.weft.audio.system.koin

import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module

/** Koin module that exposes the system audio contribution to an app graph. */
@Module
@ComponentScan
@Configuration
public class SystemAudioKoinModule
