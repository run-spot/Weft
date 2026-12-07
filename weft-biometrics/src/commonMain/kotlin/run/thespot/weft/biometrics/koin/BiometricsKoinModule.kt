package run.thespot.weft.biometrics.koin

import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single
import run.thespot.weft.biometrics.Biometrics
import run.thespot.weft.core.WeftConfig
import run.thespot.weft.core.WeftContribution

/** Koin contribution for the biometric prompt and platform secure store capability. */
@Single
public class BiometricsWeftContribution : WeftContribution {
    override fun install(config: WeftConfig) {
        config.install(Biometrics)
    }
}

/** Koin module that exposes this artifact's Weft contribution. */
@Module
@ComponentScan
@Configuration
public class BiometricsKoinModule
