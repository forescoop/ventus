import Ventus
import VentusOpenMeteo
import VentusMetNorway

public enum VentusProviders {
    public static func register() {
        ForecastProviderRegistry.register(OpenMeteoForecastService.option)
        ForecastProviderRegistry.register(MetNorwayForecastService.option)
    }
}
