import XCTest
@testable import Ventus
@testable import VentusProviders

final class VentusAppTests: XCTestCase {
    func testTheStoreAppRegistersPublicProvidersOnly() {
        VentusProviders.register()
        XCTAssertEqual(ForecastProviderRegistry.options.map(\.id), ["open-meteo", "metno", "accuweather", "weatherkit", "pirateweather", "stormglass"])
        XCTAssertEqual(ForecastProviderRegistry.current.providerShortName, "OM · MET · APL")
    }

    func testTheKeychainGroupNeedsATeamPrefix() {
        XCTAssertEqual(VentusProviders.keychainGroup(from: "27XTSJS68A.org.forescoop.iOSnowatch.shared"), "27XTSJS68A.org.forescoop.iOSnowatch.shared")
        XCTAssertNil(VentusProviders.keychainGroup(from: "org.forescoop.iOSnowatch.shared"))
        XCTAssertNil(VentusProviders.keychainGroup(from: "$(AppIdentifierPrefix)org.forescoop.iOSnowatch.shared"))
        XCTAssertNil(VentusProviders.keychainGroup(from: ""))
        XCTAssertNil(VentusProviders.keychainGroup(from: nil))
    }

    func testCityTableMatchesTheWebsite() throws {
        let url = URL(fileURLWithPath: #filePath).deletingLastPathComponent().appendingPathComponent("../../Website/public/cities.js")
        let script = try String(contentsOf: url, encoding: .utf8)
        let websiteIDs = script.matches(of: /id: "([a-z-]+)"/).map { String($0.1) }
        XCTAssertEqual(websiteIDs, VentusCities.all.map(\.spotID))
    }
}
