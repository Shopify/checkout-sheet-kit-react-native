/*
 MIT License

 Copyright 2023 - Present, Shopify Inc.

 Permission is hereby granted, free of charge, to any person obtaining a copy
 of this software and associated documentation files (the "Software"), to deal
 in the Software without restriction, including without limitation the rights
 to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 copies of the Software, and to permit persons to whom the Software is
 furnished to do so, subject to the following conditions:

 The above copyright notice and this permission notice shall be included in all
 copies or substantial portions of the Software.

 THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

import Foundation
@testable import CheckoutSheetKitReactNativeSwift
@testable import ShopifyCheckoutSheetKit
import XCTest

class ShopifyCheckoutSheetKitTests: XCTestCase {
    private var shopifyCheckoutSheetKit: RCTShopifyCheckoutSheetKit!

    override func setUp() {
        super.setUp()
        shopifyCheckoutSheetKit = getShopifyCheckoutSheetKit()
        resetShopifyCheckoutSheetKitDefaults()
    }

    override func tearDown() {
        shopifyCheckoutSheetKit = nil
        super.tearDown()
    }

    private func resetShopifyCheckoutSheetKitDefaults() {
        ShopifyCheckoutSheetKit.configuration.preloading = Configuration.Preloading(enabled: true)
        ShopifyCheckoutSheetKit.configuration.colorScheme = .automatic
        ShopifyCheckoutSheetKit.configuration.closeButtonTintColor = nil
        ShopifyCheckoutSheetKit.configuration.logLevel = LogLevel.error
    }

    private func getShopifyCheckoutSheetKit() -> RCTShopifyCheckoutSheetKit {
        return RCTShopifyCheckoutSheetKit()
    }

    /// getConfig
    func testReturnsDefaultConfig() {
        // Call getConfig and capture the result
        let result = shopifyCheckoutSheetKit.getConfig() as? [String: Any]

        // Verify that getConfig returned the expected result
        XCTAssertEqual(result?["preloading"] as? Bool, true)
        XCTAssertEqual(result?["colorScheme"] as? String, "automatic")
    }

    /// configure
    func testConfigure() {
        let configuration: [AnyHashable: Any] = [
            "preloading": true,
            "colorScheme": "dark",
            "colors": [
                "ios": [
                    "tintColor": "#FF0000",
                    "backgroundColor": "#0000FF"
                ]
            ]
        ]

        shopifyCheckoutSheetKit.setConfig(configuration)

        XCTAssertTrue(ShopifyCheckoutSheetKit.configuration.preloading.enabled)
        XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.colorScheme, .dark)
        XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.tintColor, UIColor(hex: "#FF0000"))
        XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.backgroundColor, UIColor(hex: "#0000FF"))
    }

    func testConfigureWithPartialConfig() {
        let configuration: [AnyHashable: Any] = [
            "preloading": false
        ]

        shopifyCheckoutSheetKit.setConfig(configuration)

        XCTAssertFalse(ShopifyCheckoutSheetKit.configuration.preloading.enabled)
    }

    func testConfigureWithInvalidColors() {
        let configuration: [AnyHashable: Any] = [
            "colors": [
                "ios": [
                    "tintColor": "invalid"
                ]
            ]
        ]

        let defaultColorFallback = UIColor(red: 0, green: 0, blue: 0, alpha: 1)
        shopifyCheckoutSheetKit.setConfig(configuration)

        XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.tintColor, defaultColorFallback)
    }

  func testConfigureWithCloseButtonColor() {
    let configuration: [AnyHashable: Any] = [
      "colors": [
        "ios": [
          "closeButtonColor": "#FF0000"
        ]
      ]
    ]

    shopifyCheckoutSheetKit.setConfig(configuration)

    XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.closeButtonTintColor, UIColor(hex: "#FF0000"))
  }

  func testConfigureWithInvalidCloseButtonColor() {
    let configuration: [AnyHashable: Any] = [
      "colors": [
        "ios": [
          "closeButtonColor": "invalid"
        ]
      ]
    ]

    let defaultColorFallback = UIColor(red: 0, green: 0, blue: 0, alpha: 1)
    shopifyCheckoutSheetKit.setConfig(configuration)

    XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.closeButtonTintColor, defaultColorFallback)
  }

  func testConfigureWithoutCloseButtonColor() {
    let configuration: [AnyHashable: Any] = [
      "colors": [
        "ios": [
          "tintColor": "#FF0000"
        ]
      ]
    ]

    shopifyCheckoutSheetKit.setConfig(configuration)

    // closeButtonTintColor should remain nil when not specified (uses system default)
    XCTAssertNil(ShopifyCheckoutSheetKit.configuration.closeButtonTintColor)
  }

  func testGetConfigIncludesCloseButtonColor() {
    // Set a close button color
    let configuration: [AnyHashable: Any] = [
      "colors": [
        "ios": [
          "closeButtonColor": "#00FF00"
        ]
      ]
    ]
    shopifyCheckoutSheetKit.setConfig(configuration)

    // Call getConfig and capture the result
    var result: [String: Any]?
    result = shopifyCheckoutSheetKit.getConfig() as? [String: Any]

    // Verify that getConfig returned the close button color
    XCTAssertNotNil(result?["closeButtonColor"])
    let returnedColor = result?["closeButtonColor"] as? UIColor
    XCTAssertEqual(returnedColor, UIColor(hex: "#00FF00"))
  }

  func testConfigureWithLogLevelDebug() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "debug"
    ]

    shopifyCheckoutSheetKit.setConfig(configuration)

    XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.logLevel, LogLevel.debug)
  }

  func testConfigureWithLogLevelError() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "error"
    ]

    shopifyCheckoutSheetKit.setConfig(configuration)

    XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.logLevel, LogLevel.error)
  }

  func testConfigureWithLogLevelNone() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "none"
    ]

    shopifyCheckoutSheetKit.setConfig(configuration)

    XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.logLevel, LogLevel.none)
  }

  func testConfigureWithInvalidLogLevelDefaultsToError() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "invalid"
    ]

    shopifyCheckoutSheetKit.setConfig(configuration)

    XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.logLevel, LogLevel.error)
  }

  func testLogLevelHandlesUppercaseDebug() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "DEBUG"
    ]

    shopifyCheckoutSheetKit.setConfig(configuration)

    XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.logLevel, LogLevel.debug)
  }

  func testLogLevelHandlesMixedCaseDebug() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "Debug"
    ]

    shopifyCheckoutSheetKit.setConfig(configuration)

    XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.logLevel, LogLevel.debug)
  }

  func testLogLevelHandlesUppercaseError() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "ERROR"
    ]

    shopifyCheckoutSheetKit.setConfig(configuration)

    XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.logLevel, LogLevel.error)
  }

  func testSetConfigWithoutLogLevelDefaultsToError() {
    let configuration: [AnyHashable: Any] = [
      "preloading": true
    ]

    shopifyCheckoutSheetKit.setConfig(configuration)

    XCTAssertEqual(ShopifyCheckoutSheetKit.configuration.logLevel, LogLevel.error)
  }

  func testGetConfigIncludesLogLevel() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "debug"
    ]
    shopifyCheckoutSheetKit.setConfig(configuration)

    var result: [String: Any]?
    result = shopifyCheckoutSheetKit.getConfig() as? [String: Any]

    XCTAssertEqual(result?["logLevel"] as? String, "debug")
  }

  func testGetConfigReturnsDefaultLogLevel() {
    var result: [String: Any]?
    result = shopifyCheckoutSheetKit.getConfig() as? [String: Any]

    XCTAssertEqual(result?["logLevel"] as? String, "error")
  }

  func testGetConfigReturnsDebugForDebugLogLevel() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "debug"
    ]
    shopifyCheckoutSheetKit.setConfig(configuration)

    var result: [String: Any]?
    result = shopifyCheckoutSheetKit.getConfig() as? [String: Any]

    XCTAssertEqual(result?["logLevel"] as? String, "debug")
  }

  func testGetConfigReturnsErrorForErrorLogLevel() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "error"
    ]
    shopifyCheckoutSheetKit.setConfig(configuration)

    var result: [String: Any]?
    result = shopifyCheckoutSheetKit.getConfig() as? [String: Any]

    XCTAssertEqual(result?["logLevel"] as? String, "error")
  }

  func testGetConfigReturnsErrorForNoneLogLevel() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "none"
    ]
    shopifyCheckoutSheetKit.setConfig(configuration)

    var result: [String: Any]?
    result = shopifyCheckoutSheetKit.getConfig() as? [String: Any]

    XCTAssertEqual(result?["logLevel"] as? String, "error")
  }

  func testGetConfigReturnsErrorForInvalidLogLevel() {
    let configuration: [AnyHashable: Any] = [
      "logLevel": "invalid"
    ]
    shopifyCheckoutSheetKit.setConfig(configuration)

    var result: [String: Any]?
    result = shopifyCheckoutSheetKit.getConfig() as? [String: Any]

    XCTAssertEqual(result?["logLevel"] as? String, "error")
  }

    /// checkoutDidComplete
    func testCheckoutDidCompleteSendsEvent() {
        let event = CheckoutCompletedEvent(
            orderDetails: CheckoutCompletedEvent.OrderDetails(
                billingAddress: CheckoutCompletedEvent.Address(
                    address1: "650 King Street",
                    address2: nil,
                    city: "Toronto",
                    countryCode: "CA",
                    firstName: "Evelyn",
                    lastName: "Hartley",
                    name: "Shopify",
                    phone: nil,
                    postalCode: nil,
                    referenceId: nil,
                    zoneCode: "ON"
                ),
                cart: CheckoutCompletedEvent.CartInfo(
                    lines: [],
                    price: CheckoutCompletedEvent.Price(
                        discounts: nil,
                        shipping: CheckoutCompletedEvent.Money(amount: nil, currencyCode: nil),
                        subtotal: CheckoutCompletedEvent.Money(amount: nil, currencyCode: nil),
                        taxes: CheckoutCompletedEvent.Money(amount: nil, currencyCode: nil),
                        total: CheckoutCompletedEvent.Money(amount: nil, currencyCode: nil)
                    ),
                    token: "token"
                ),
                deliveries: nil,
                email: "test@shopify.com",
                id: "test-order-id",
                paymentMethods: nil,
                phone: nil
            )
        )
        let mock = mockSendEvent(eventName: "completed")

        mock.startObserving()
        mock.checkoutDidComplete(event: event)

        XCTAssertTrue(mock.didSendEvent)
        if let eventBody = mock.eventBody as? CheckoutCompletedEvent {
            XCTAssertEqual(eventBody.orderDetails.id, "test-order-id")
            XCTAssertEqual(eventBody.orderDetails.billingAddress?.address1, "650 King Street")
            XCTAssertEqual(eventBody.orderDetails.billingAddress?.name, "Shopify")
            XCTAssertEqual(eventBody.orderDetails.email, "test@shopify.com")
            XCTAssertEqual(eventBody.orderDetails.cart.token, "token")
        }
    }

    /// checkoutDidCancel
    func testCheckoutDidCancelSendsEvent() {
        let mock = mockAsyncSendEvent(eventName: "close")

        let expectation = self.expectation(description: "CheckoutDidCancel")

        mock.sendEventImplementation = { name, _ in
            if name == "close" {
                mock.didSendEvent = true
                expectation.fulfill()
            }
        }

        mock.checkoutSheet = MockCheckoutSheet()
        mock.startObserving()
        mock.checkoutDidCancel()

        // Wait for the expectation to be fulfilled
        waitForExpectations(timeout: 1, handler: nil)

        XCTAssertTrue(mock.didSendEvent)

        // swiftlint:disable:next force_cast
        XCTAssertTrue((mock.checkoutSheet as! MockCheckoutSheet).dismissWasCalled)
    }

    /// checkoutDidEmitWebPixelEvent
    func testCheckoutDidEmitStandardWebPixelEvent() {
        let mock = mockSendEvent(eventName: "pixel")

        let context = Context(
            document: WebPixelsDocument(
                characterSet: "utf8",
                location: nil,
                referrer: "test",
                title: nil
            ),
            navigator: nil,
            window: nil
        )
        let event = StandardEvent(context: context, id: "test", name: "test", timestamp: "test", data: nil)
        let pixelEvent = PixelEvent.standardEvent(event)

        mock.startObserving()
        mock.checkoutDidEmitWebPixelEvent(event: pixelEvent)

        XCTAssertTrue(mock.didSendEvent)
        if let eventBody = mock.eventBody as? [String: Any] {
            XCTAssertEqual(eventBody["type"] as? String, "STANDARD")
            XCTAssertEqual(eventBody["id"] as? String, "test")
            XCTAssertEqual(eventBody["name"] as? String, "test")
            XCTAssertEqual(eventBody["timestamp"] as? String, "test")
            // swiftlint:disable:next force_cast
            XCTAssertEqual(eventBody["context"] as! [String: [String: String?]], [
                "document": [
                    "characterSet": "utf8",
                    "referrer": "test"
                ]
            ])
        } else {
            XCTFail("Failed to parse standard event")
        }
    }

    func testCheckoutDidEmitCustomWebPixelEvent() {
        let mock = mockSendEvent(eventName: "pixel")

        let context = Context(
            document: WebPixelsDocument(
                characterSet: "utf8",
                location: nil,
                referrer: "test",
                title: nil
            ),
            navigator: nil,
            window: nil
        )
        let customData = "{\"nestedData\": {\"someAttribute\": \"456\"}}"
        let event = CustomEvent(context: context, customData: customData, id: "test", name: "test", timestamp: "test")
        let pixelEvent = PixelEvent.customEvent(event)

        mock.startObserving()
        mock.checkoutDidEmitWebPixelEvent(event: pixelEvent)

        XCTAssertTrue(mock.didSendEvent)
        if let eventBody = mock.eventBody as? [String: Any] {
            XCTAssertEqual(eventBody["type"] as? String, "CUSTOM")
            XCTAssertEqual(eventBody["id"] as? String, "test")
            XCTAssertEqual(eventBody["name"] as? String, "test")
            XCTAssertEqual(eventBody["timestamp"] as? String, "test")
            // swiftlint:disable:next force_cast
            XCTAssertEqual(eventBody["context"] as! [String: [String: String?]], [
                "document": [
                    "characterSet": "utf8",
                    "referrer": "test"
                ]
            ])
            // swiftlint:disable:next force_cast
            XCTAssertEqual(eventBody["customData"] as! [String: [String: String]], [
                "nestedData": [
                    "someAttribute": "456"
                ]
            ])
        } else {
            XCTFail("Failed to parse custom event")
        }
    }

    private func mockSendEvent(eventName: String) -> RCTShopifyCheckoutSheetKitMock {
        let mock = RCTShopifyCheckoutSheetKitMock()
        mock.eventName = eventName
        return mock
    }

    private func mockAsyncSendEvent(eventName: String) -> AsyncRCTShopifyCheckoutSheetKitMock {
        let mock = AsyncRCTShopifyCheckoutSheetKitMock()
        mock.eventName = eventName
        return mock
    }
}

class RCTShopifyCheckoutSheetKitMock: RCTShopifyCheckoutSheetKit {
    var didSendEvent = false
    var eventName: String?
    var eventBody: Any!

    override func sendEvent(withName name: String!, body: Any!) {
        if name == eventName {
            didSendEvent = true
            eventBody = body
        }
    }
}

extension RCTShopifyCheckoutSheetKit {
    func getConfig() -> NSDictionary {
        var configuration: NSDictionary?

        getConfig({ result in
            configuration = result as? NSDictionary
        }, reject: { _, _, _ in })

        return configuration ?? [:]
    }

    func configureAcceleratedCheckouts(
        _ storefrontDomain: String,
        storefrontAccessToken: String,
        customerEmail: String?,
        customerPhoneNumber: String?,
        customerAccessToken: String?,
        applePayMerchantIdentifier: String?,
        applyPayContactFields: [String]?,
        supportedShippingCountries: [String]?
    ) -> NSNumber {
        var configured = NSNumber(value: false)

        configureAcceleratedCheckouts(
            storefrontDomain,
            storefrontAccessToken: storefrontAccessToken,
            customerEmail: customerEmail,
            customerPhoneNumber: customerPhoneNumber,
            customerAccessToken: customerAccessToken,
            applePayMerchantIdentifier: applePayMerchantIdentifier,
            applyPayContactFields: applyPayContactFields,
            supportedShippingCountries: supportedShippingCountries,
            resolve: { result in
                configured = result as? NSNumber ?? NSNumber(value: false)
            },
            reject: { _, _, _ in }
        )

        return configured
    }

    func isAcceleratedCheckoutAvailable() -> NSNumber {
        var available = NSNumber(value: false)

        isAcceleratedCheckoutAvailable({ result in
            available = result as? NSNumber ?? NSNumber(value: false)
        }, reject: { _, _, _ in })

        return available
    }

    func isApplePayAvailable() -> NSNumber {
        var available = NSNumber(value: false)

        isApplePayAvailable({ result in
            available = result as? NSNumber ?? NSNumber(value: false)
        }, reject: { _, _, _ in })

        return available
    }
}

class AsyncRCTShopifyCheckoutSheetKitMock: RCTShopifyCheckoutSheetKit {
    var didSendEvent = false
    var eventName: String?
    var sendEventImplementation: ((String?, Any?) -> Void)?

    override func sendEvent(withName name: String!, body: Any!) {
        sendEventImplementation?(name, body)
    }
}

class MockCheckoutSheet: UIViewController {
    var dismissWasCalled = false

    override func dismiss(animated flag: Bool, completion: (() -> Void)? = nil) {
        dismissWasCalled = true
        super.dismiss(animated: flag, completion: completion)
    }
}
