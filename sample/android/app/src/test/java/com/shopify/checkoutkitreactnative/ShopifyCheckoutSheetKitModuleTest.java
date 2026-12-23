package com.shopify.checkoutkitreactnative;

import androidx.activity.ComponentActivity;

import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.JavaOnlyArray;
import com.facebook.react.bridge.JavaOnlyMap;
import com.facebook.react.bridge.Promise;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.WritableMap;
import com.facebook.react.modules.core.DeviceEventManagerModule;
import com.shopify.checkoutsheetkit.CheckoutExpiredException;
import com.shopify.checkoutsheetkit.CheckoutSheetKitDialog;
import com.shopify.checkoutsheetkit.CheckoutSheetKitException;
import com.shopify.checkoutsheetkit.CheckoutUnavailableException;
import com.shopify.checkoutsheetkit.ClientException;
import com.shopify.checkoutsheetkit.ConfigurationException;
import com.shopify.checkoutsheetkit.HttpException;
import com.shopify.checkoutsheetkit.ShopifyCheckoutSheetKit;
import com.shopify.checkoutsheetkit.Preloading;
import com.shopify.checkoutsheetkit.Color;
import com.shopify.checkoutsheetkit.ColorScheme;
import com.shopify.checkoutsheetkit.LogLevel;
import com.shopify.checkoutsheetkit.pixelevents.PixelEvent;
import com.shopify.checkoutsheetkit.pixelevents.Checkout;
import com.shopify.checkoutsheetkit.pixelevents.MoneyV2;
import com.shopify.checkoutsheetkit.pixelevents.StandardPixelEvent;
import com.shopify.checkoutsheetkit.pixelevents.StandardPixelEventData;
import com.shopify.checkoutsheetkit.pixelevents.CustomPixelEvent;
import com.shopify.checkoutsheetkit.pixelevents.EventType;
import com.shopify.checkoutsheetkit.lifecycleevents.CheckoutCompletedEvent;
import com.shopify.checkoutsheetkit.lifecycleevents.OrderDetails;
import com.shopify.checkoutsheetkit.lifecycleevents.CartInfo;
import com.shopify.checkoutsheetkit.lifecycleevents.CartLine;
import com.shopify.checkoutsheetkit.lifecycleevents.DeliveryDetails;
import com.shopify.checkoutsheetkit.lifecycleevents.DeliveryInfo;
import com.shopify.checkoutsheetkit.lifecycleevents.PaymentMethod;
import com.shopify.checkoutsheetkit.lifecycleevents.Price;
import com.shopify.reactnative.checkoutsheetkit.ShopifyCheckoutSheetKitModule;
import com.shopify.reactnative.checkoutsheetkit.ShopifyCheckoutSheetKitPackage;
import com.shopify.reactnative.checkoutsheetkit.CustomCheckoutEventProcessor;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.MockitoJUnitRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import android.content.Context;
import android.webkit.GeolocationPermissions;

import kotlinx.serialization.json.Json;
import kotlinx.serialization.json.JsonNull;
import kotlinx.serialization.json.JsonObject;

import static kotlinx.serialization.json.JsonElementKt.JsonPrimitive;
import static kotlinx.serialization.json.JsonElementKt.getJsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RunWith(MockitoJUnitRunner.class)
public class ShopifyCheckoutSheetKitModuleTest {
  @Mock
  private ReactApplicationContext mockReactContext;
  @Mock
  private ComponentActivity mockComponentActivity;
  @Mock
  private CheckoutSheetKitDialog mockDialog;
  @Mock
  private DeviceEventManagerModule.RCTDeviceEventEmitter mockEventEmitter;
  @Mock
  private Context mockContext;

  @Captor
  ArgumentCaptor<Runnable> runnableCaptor;
  @Captor
  private ArgumentCaptor<String> stringCaptor;

  private ShopifyCheckoutSheetKitModule shopifyCheckoutSheetKitModule;

  // Store initial configuration to restore after each test
  private Preloading initialPreloading;
  private ColorScheme initialColorScheme;
  private LogLevel initialLogLevel;

  // Mock for Arguments.createMap() to avoid native library loading
  private MockedStatic<Arguments> mockedArguments;

  // Test constants for color configuration
  private static final String BACKGROUND_COLOR = "#FFFFFF";
  private static final String PROGRESS_INDICATOR = "#000000";
  private static final String HEADER_BACKGROUND_COLOR = "#FFFFFF";
  private static final String HEADER_TEXT_COLOR = "#000000";

  // Dark theme colors
  private static final String DARK_BACKGROUND_COLOR = "#000000";
  private static final String DARK_PROGRESS_INDICATOR = "#FFFFFF";
  private static final String DARK_HEADER_BACKGROUND_COLOR = "#000000";
  private static final String DARK_HEADER_TEXT_COLOR = "#FFFFFF";

  @Before
  public void setup() {
    mockedArguments = Mockito.mockStatic(Arguments.class);
    mockedArguments.when(Arguments::createMap).thenAnswer(invocation -> new JavaOnlyMap());

    when(mockReactContext.getCurrentActivity()).thenReturn(mockComponentActivity);
    when(mockReactContext.getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class))
        .thenReturn(mockEventEmitter);
    shopifyCheckoutSheetKitModule = new ShopifyCheckoutSheetKitModule(mockReactContext);

    // Capture initial configuration state to restore after each test
    initialPreloading = ShopifyCheckoutSheetKitModule.checkoutConfig.getPreloading();
    initialColorScheme = ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme();
    initialLogLevel = ShopifyCheckoutSheetKitModule.checkoutConfig.getLogLevel();
  }

  @After
  public void tearDown() {
    // Close mocked static
    if (mockedArguments != null) {
      mockedArguments.close();
    }

    // Reset configuration to initial state after each test
    ShopifyCheckoutSheetKit.configure(configuration -> {
      configuration.setPreloading(initialPreloading);
      configuration.setColorScheme(initialColorScheme);
      configuration.setLogLevel(initialLogLevel);
      ShopifyCheckoutSheetKitModule.checkoutConfig = configuration;
    });
  }

  /**
   * Core Methods
   */

  @Test
  public void testPresentAndDismissOnlyClosesTheCheckoutOnce() {
    shopifyCheckoutSheetKitModule.dismiss();
    presentCheckout();

    shopifyCheckoutSheetKitModule.dismiss();
    shopifyCheckoutSheetKitModule.dismiss();

    verify(mockDialog).dismiss();
  }

  @Test
  public void testPresentAndPreloadWithoutAnActivityAreIgnored() {
    when(mockReactContext.getCurrentActivity()).thenReturn(null);
    try (MockedStatic<ShopifyCheckoutSheetKit> kit = mockStatic(ShopifyCheckoutSheetKit.class)) {
      shopifyCheckoutSheetKitModule.preload("https://example.com/checkout");
      shopifyCheckoutSheetKitModule.present("https://example.com/checkout");

      kit.verifyNoInteractions();
    }
  }

  @Test
  public void testInvalidateCacheInvalidatesNativeCheckout() {
    try (MockedStatic<ShopifyCheckoutSheetKit> kit = mockStatic(ShopifyCheckoutSheetKit.class)) {
      shopifyCheckoutSheetKitModule.invalidateCache();

      kit.verify(ShopifyCheckoutSheetKit::invalidate);
    }
  }

  @Test
  public void testCanPreloadCheckout() {
    try (MockedStatic<ShopifyCheckoutSheetKit> mockedShopifyCheckoutSheetKit = Mockito
        .mockStatic(ShopifyCheckoutSheetKit.class)) {
      String checkoutUrl = "https://shopify.com";
      shopifyCheckoutSheetKitModule.preload(checkoutUrl);

      mockedShopifyCheckoutSheetKit.verify(() -> {
        ShopifyCheckoutSheetKit.preload(eq(checkoutUrl), any());
      });
    }
  }

  /**
   * Module name and version
   */

  @Test
  public void testPackageRegistersAndResolvesTheCheckoutModule() {
    ShopifyCheckoutSheetKitPackage checkoutPackage = new ShopifyCheckoutSheetKitPackage();
    String name = "ShopifyCheckoutSheetKit";

    assertThat(checkoutPackage.getReactModuleInfoProvider().getReactModuleInfos()).containsKey(name);
    assertThat(checkoutPackage.getModule(name, mockReactContext)).isInstanceOf(ShopifyCheckoutSheetKitModule.class);
    assertThat(checkoutPackage.getModule("OtherModule", mockReactContext)).isNull();
  }

  @Test
  public void testModuleName() {
    assertThat(shopifyCheckoutSheetKitModule.getName())
        .isEqualTo("ShopifyCheckoutSheetKit");
  }

  @Test
  public void testConstants() {
    assertThat(shopifyCheckoutSheetKitModule.getConstants())
        .isNotNull()
        .containsKey("version");
  }

  /**
   * Configuration
   */

  @Test
  public void testHasCorrectDefaultConfiguration() {
    // Test that the module starts with sensible defaults
    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getPreloading().getEnabled())
        .isTrue();

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme().getId())
        .isEqualTo("automatic");
  }

  @Test
  public void testCanDisablePreloading() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putBoolean("preloading", false);

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getPreloading().getEnabled())
        .isFalse();
  }

  @Test
  public void testCanSetDarkColorScheme() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("colorScheme", "dark");

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme().getId())
        .isEqualTo("dark");
  }

  @Test
  public void testWebColorSchemeAppliesNativeOverridesAndPreservesAlpha() {
    JavaOnlyMap colors = createValidLightColors();
    colors.putString("backgroundColor", "#123456");
    colors.putString("closeButtonColor", "#80ABCDEF");
    shopifyCheckoutSheetKitModule.setConfig(createConfigWithAndroidColors("web_default", colors));

    assertThat(getResolvedConfig().getString("colorScheme")).isEqualTo("web_default");
    ColorScheme.Web scheme = (ColorScheme.Web) ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme();
    assertThat(scheme.getColors().getWebViewBackground()).isEqualTo(new Color.SRGB(0xFF123456));
    assertThat(scheme.getColors().getCloseIconTint()).isEqualTo(new Color.SRGB(0x80ABCDEF));
  }

  @Test
  public void testUnknownColorSchemeFallsBackToAutomatic() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("colorScheme", "unknown");

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(getResolvedConfig().getString("colorScheme")).isEqualTo("automatic");
  }

  @Test
  public void testCanConfigureLightColorSchemeWithValidColors() {
    JavaOnlyMap androidColors = createValidLightColors();
    JavaOnlyMap config = createConfigWithAndroidColors("light", androidColors);

    shopifyCheckoutSheetKitModule.setConfig(config);

    ColorScheme.Light scheme = (ColorScheme.Light) ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme();
    assertThat(scheme.getColors().getWebViewBackground()).isEqualTo(new Color.SRGB(0xFFFFFFFF));
  }

  @Test
  public void testCanConfigureDarkColorSchemeWithValidColors() {
    JavaOnlyMap androidColors = createValidDarkColors();
    JavaOnlyMap config = createConfigWithAndroidColors("dark", androidColors);

    shopifyCheckoutSheetKitModule.setConfig(config);

    ColorScheme.Dark scheme = (ColorScheme.Dark) ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme();
    assertThat(scheme.getColors().getWebViewBackground()).isEqualTo(new Color.SRGB(0xFF000000));
  }

  @Test
  public void testColorsOnlyUpdateKeepsTheSelectedScheme() {
    shopifyCheckoutSheetKitModule.setConfig(JavaOnlyMap.of("colorScheme", "dark"));
    JavaOnlyMap colors = createValidDarkColors();
    colors.putString("headerTextColor", "#123456");

    shopifyCheckoutSheetKitModule.setConfig(JavaOnlyMap.of("colors", JavaOnlyMap.of("android", colors)));

    ColorScheme.Dark scheme = (ColorScheme.Dark) ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme();
    assertThat(scheme.getColors().getHeaderFont()).isEqualTo(new Color.SRGB(0xFF123456));
  }

  @Test
  public void testCanConfigureAutomaticColorSchemeWithLightAndDarkColors() {
    JavaOnlyMap lightColors = createValidLightColors();
    lightColors.putString("progressIndicator", "#2d2a38");
    lightColors.putNull("closeButtonColor");
    JavaOnlyMap darkColors = createValidDarkColors();
    darkColors.putString("progressIndicator", "#0087ff");
    darkColors.putString("closeButtonColor", "#ffffff");
    JavaOnlyMap androidColors = JavaOnlyMap.of("light", lightColors, "dark", darkColors);

    shopifyCheckoutSheetKitModule.setConfig(createConfigWithAndroidColors("automatic", androidColors));

    ColorScheme.Automatic scheme = (ColorScheme.Automatic) ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme();
    assertThat(scheme.getLightColors().getProgressIndicator()).isEqualTo(new Color.SRGB(0xFF2D2A38));
    assertThat(scheme.getDarkColors().getProgressIndicator()).isEqualTo(new Color.SRGB(0xFF0087FF));
    assertThat(scheme.getLightColors().getCloseIconTint()).isNull();
    assertThat(scheme.getDarkColors().getCloseIconTint()).isEqualTo(new Color.SRGB(0xFFFFFFFF));
  }

  @Test
  public void testAutomaticOverridesApplyWhenUsingTheDefaultScheme() {
    JavaOnlyMap androidColors = JavaOnlyMap.of("light", createValidLightColors(), "dark", createValidDarkColors());
    JavaOnlyMap config = JavaOnlyMap.of("colors", JavaOnlyMap.of("android", androidColors));

    shopifyCheckoutSheetKitModule.setConfig(config);

    ColorScheme.Automatic scheme = (ColorScheme.Automatic) ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme();
    assertThat(scheme.getLightColors().getWebViewBackground()).isEqualTo(new Color.SRGB(0xFFFFFFFF));
    assertThat(scheme.getDarkColors().getWebViewBackground()).isEqualTo(new Color.SRGB(0xFF000000));
  }

  @Test
  public void testAutomaticSchemeKeepsBothDefaultsWhenOnePaletteIsInvalid() {
    JavaOnlyMap invalidDarkColors = createValidDarkColors();
    invalidDarkColors.putString("progressIndicator", "invalid");
    JavaOnlyMap androidColors = JavaOnlyMap.of("light", createValidLightColors(), "dark", invalidDarkColors);

    shopifyCheckoutSheetKitModule.setConfig(createConfigWithAndroidColors("automatic", androidColors));

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme()).isEqualTo(new ColorScheme.Automatic());
  }

  @Test
  public void testAutomaticSchemeKeepsBothDefaultsWhenOnePaletteIsMissing() {
    JavaOnlyMap androidColors = JavaOnlyMap.of("dark", createValidDarkColors());

    shopifyCheckoutSheetKitModule.setConfig(createConfigWithAndroidColors("automatic", androidColors));

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme()).isEqualTo(new ColorScheme.Automatic());
  }

  @Test
  public void testAutomaticSchemeIgnoresNonMapPalette() {
    JavaOnlyMap androidColors = JavaOnlyMap.of("light", "invalid", "dark", createValidDarkColors());

    shopifyCheckoutSheetKitModule.setConfig(createConfigWithAndroidColors("automatic", androidColors));

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme()).isEqualTo(new ColorScheme.Automatic());
  }

  @Test
  public void testAutomaticSchemeIgnoresNonStringColor() {
    JavaOnlyMap light = createValidLightColors();
    light.putInt("headerTextColor", 42);
    JavaOnlyMap androidColors = JavaOnlyMap.of("light", light, "dark", createValidDarkColors());

    shopifyCheckoutSheetKitModule.setConfig(createConfigWithAndroidColors("automatic", androidColors));

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme()).isEqualTo(new ColorScheme.Automatic());
  }

  @Test
  public void testInvalidColorConfigurationFallsBackToBasicScheme() {
    JavaOnlyMap androidColors = new JavaOnlyMap();
    androidColors.putString("backgroundColor", "invalid-color");
    androidColors.putString("progressIndicator", PROGRESS_INDICATOR);
    androidColors.putString("headerBackgroundColor", HEADER_BACKGROUND_COLOR);
    androidColors.putString("headerTextColor", HEADER_TEXT_COLOR);

    JavaOnlyMap config = createConfigWithAndroidColors("light", androidColors);

    // Should not throw exception
    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme()).isEqualTo(new ColorScheme.Light());
  }

  @Test
  public void testPartialColorConfigurationIsRejected() {
    JavaOnlyMap androidColors = new JavaOnlyMap();
    androidColors.putString("backgroundColor", BACKGROUND_COLOR);
    // Missing other required colors

    JavaOnlyMap config = createConfigWithAndroidColors("light", androidColors);

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme()).isEqualTo(new ColorScheme.Light());
  }

  @Test
  public void testCanSetConfigWithCloseButtonColor() {
    JavaOnlyMap androidColors = createValidLightColors();
    androidColors.putString("closeButtonColor", "#FF0000");

    JavaOnlyMap config = createConfigWithAndroidColors("light", androidColors);

    shopifyCheckoutSheetKitModule.setConfig(config);

    ColorScheme.Light scheme = (ColorScheme.Light) ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme();
    assertThat(scheme.getColors().getCloseIconTint()).isEqualTo(new Color.SRGB(0xFFFF0000));
  }

  @Test
  public void testCanSetConfigWithMissingCloseButtonColor() {
    // Missing closeButtonColor - should not crash
    JavaOnlyMap androidColors = createValidLightColors();
    JavaOnlyMap config = createConfigWithAndroidColors("light", androidColors);

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme().getId())
        .isEqualTo("light");
  }

  @Test
  public void testNullCloseButtonColorKeepsOtherOverridesAndDefaultTint() {
    JavaOnlyMap colors = createValidLightColors();
    colors.putNull("closeButtonColor");

    shopifyCheckoutSheetKitModule.setConfig(createConfigWithAndroidColors("light", colors));

    ColorScheme.Light scheme = (ColorScheme.Light) ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme();
    assertThat(scheme.getColors().getWebViewBackground()).isEqualTo(new Color.SRGB(0xFFFFFFFF));
    assertThat(scheme.getColors().getCloseIconTint()).isNull();
  }

  @Test
  public void testCanSetConfigWithInvalidCloseButtonColor() {
    JavaOnlyMap androidColors = createValidLightColors();
    androidColors.putString("closeButtonColor", "invalid-color");
    JavaOnlyMap config = createConfigWithAndroidColors("light", androidColors);

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme()).isEqualTo(new ColorScheme.Light());
  }

  /**
   * Log Level Configuration
   */

  @Test
  public void testCanSetLogLevelDebug() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("logLevel", "debug");

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getLogLevel())
        .isEqualTo(LogLevel.DEBUG);
  }

  @Test
  public void testCanSetLogLevelError() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("logLevel", "error");

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getLogLevel())
        .isEqualTo(LogLevel.ERROR);
  }

  @Test
  public void testCanSetLogLevelNone() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("logLevel", "none");

    shopifyCheckoutSheetKitModule.setConfig(config);

    // "none" maps to ERROR on Android (closest equivalent)
    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getLogLevel())
        .isEqualTo(LogLevel.ERROR);
  }

  @Test
  public void testInvalidLogLevelDefaultsToError() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("logLevel", "invalid");

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getLogLevel())
        .isEqualTo(LogLevel.ERROR);
  }

  @Test
  public void testLogLevelHandlesUppercaseDebug() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("logLevel", "DEBUG");

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getLogLevel())
        .isEqualTo(LogLevel.DEBUG);
  }

  @Test
  public void testLogLevelHandlesMixedCaseDebug() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("logLevel", "Debug");

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getLogLevel())
        .isEqualTo(LogLevel.DEBUG);
  }

  @Test
  public void testLogLevelHandlesUppercaseError() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("logLevel", "ERROR");

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getLogLevel())
        .isEqualTo(LogLevel.ERROR);
  }

  @Test
  public void testSetConfigWithoutLogLevelDefaultsToError() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putBoolean("preloading", true);

    shopifyCheckoutSheetKitModule.setConfig(config);

    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getLogLevel())
        .isEqualTo(LogLevel.ERROR);
  }

  @Test
  public void testGetConfigReturnsDebugForDebugLogLevel() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("logLevel", "debug");

    shopifyCheckoutSheetKitModule.setConfig(config);

    WritableMap result = getResolvedConfig();

    assertThat(result).isNotNull();
    assertThat(result.getString("logLevel")).isEqualTo("debug");
  }

  @Test
  public void testGetConfigReturnsErrorForErrorLogLevel() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("logLevel", "error");

    shopifyCheckoutSheetKitModule.setConfig(config);

    WritableMap result = getResolvedConfig();

    assertThat(result).isNotNull();
    assertThat(result.getString("logLevel")).isEqualTo("error");
  }

  @Test
  public void testGetConfigReturnsErrorForNoneLogLevel() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("logLevel", "none");

    shopifyCheckoutSheetKitModule.setConfig(config);

    WritableMap result = getResolvedConfig();

    assertThat(result).isNotNull();
    assertThat(result.getString("logLevel")).isEqualTo("error");
  }

  @Test
  public void testGetConfigReturnsErrorForInvalidLogLevel() {
    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("logLevel", "invalid");

    shopifyCheckoutSheetKitModule.setConfig(config);

    WritableMap result = getResolvedConfig();

    assertThat(result).isNotNull();
    assertThat(result.getString("logLevel")).isEqualTo("error");
  }

  @Test
  public void testGetConfigReturnsDefaultLogLevel() {
    WritableMap result = getResolvedConfig();

    assertThat(result).isNotNull();
    assertThat(result.getString("logLevel")).isEqualTo("error");
  }

  @Test
  public void testConfigureAcceleratedCheckoutsResolvesFalse() {
    PromiseMock promise = new PromiseMock();

    shopifyCheckoutSheetKitModule.configureAcceleratedCheckouts(
        "shop.example.com",
        "token",
        null,
        null,
        null,
        null,
        new JavaOnlyArray(),
        new JavaOnlyArray(),
        promise);

    assertThat(promise.resolvedValue).isEqualTo(false);
  }

  @Test
  public void testAcceleratedCheckoutAvailabilityResolvesFalse() {
    PromiseMock promise = new PromiseMock();

    shopifyCheckoutSheetKitModule.isAcceleratedCheckoutAvailable(promise);

    assertThat(promise.resolvedValue).isEqualTo(false);
  }

  @Test
  public void testApplePayAvailabilityResolvesFalse() {
    PromiseMock promise = new PromiseMock();

    shopifyCheckoutSheetKitModule.isApplePayAvailable(promise);

    assertThat(promise.resolvedValue).isEqualTo(false);
  }

  /**
   * Events
   */

  @Test
  public void testCanProcessStandardPixelEvents() {
    CustomCheckoutEventProcessor processor = new CustomCheckoutEventProcessor(mockContext, mockReactContext);
    Checkout checkout = Json.Default.decodeFromString(Checkout.Companion.serializer(),
        "{\"order\":{\"customer\":{\"isFirstOrder\":true}}}");

    PixelEvent standardEvent = new StandardPixelEvent(
        "test-id",
        "page_viewed",
        "2023-01-01T00:00:00Z",
        EventType.STANDARD,
        null,
        new StandardPixelEventData(checkout));

    processor.onWebPixelEvent(standardEvent);

    verify(mockEventEmitter).emit(eq("pixel"), stringCaptor.capture());

    JsonObject pixel = getJsonObject(Json.Default.parseToJsonElement(stringCaptor.getValue()));
    JsonObject data = getJsonObject(pixel.get("data"));
    JsonObject checkoutData = getJsonObject(data.get("checkout"));
    JsonObject order = getJsonObject(checkoutData.get("order"));
    assertThat(order.get("customer")).isEqualTo(Json.Default.parseToJsonElement(
        "{\"id\":null,\"firstOrder\":true}"));
    assertThat(pixel).containsEntry("id", JsonPrimitive("test-id"))
        .containsEntry("name", JsonPrimitive("page_viewed"))
        .containsEntry("type", JsonPrimitive("STANDARD"))
        .containsEntry("context", JsonNull.INSTANCE);
  }

  @Test
  public void testCanProcessCustomPixelEvents() {
    CustomCheckoutEventProcessor processor = new CustomCheckoutEventProcessor(mockContext, mockReactContext);

    PixelEvent customEvent = new CustomPixelEvent(
        "custom-id",
        "custom_event",
        "2023-01-01T00:00:00Z",
        EventType.CUSTOM,
        null,
        "{\"customAttribute\":\"value\"}");

    processor.onWebPixelEvent(customEvent);

    assertEvent("pixel",
        "{\"id\":\"custom-id\",\"name\":\"custom_event\",\"timestamp\":\"2023-01-01T00:00:00Z\","
            + "\"type\":\"CUSTOM\",\"context\":null,\"customData\":\"{\\\"customAttribute\\\":\\\"value\\\"}\"}");
  }

  @Test
  public void testGeolocationDecisionIsAppliedOnceToTheRequestingOrigin() {
    CustomCheckoutEventProcessor processor = presentCheckout();
    GeolocationPermissions.Callback callback = mock(GeolocationPermissions.Callback.class);

    processor.onGeolocationPermissionsShowPrompt("https://example.com", callback);
    assertEvent("geolocationRequest", "{\"origin\":\"https://example.com\"}");

    shopifyCheckoutSheetKitModule.initiateGeolocationRequest(true);
    shopifyCheckoutSheetKitModule.initiateGeolocationRequest(false);
    verify(callback, only()).invoke("https://example.com", true, false);
  }

  @Test
  public void testGeolocationDecisionBeforePresentationIsIgnored() {
    shopifyCheckoutSheetKitModule.initiateGeolocationRequest(true);

    CustomCheckoutEventProcessor processor = presentCheckout();
    GeolocationPermissions.Callback callback = mock(GeolocationPermissions.Callback.class);
    processor.onGeolocationPermissionsShowPrompt("https://example.com", callback);
    verifyNoInteractions(callback);
  }

  @Test
  public void testHiddenGeolocationPromptDiscardsCallbackBeforeNextRequest() {
    CustomCheckoutEventProcessor processor = presentCheckout();
    GeolocationPermissions.Callback hidden = mock(GeolocationPermissions.Callback.class);
    GeolocationPermissions.Callback current = mock(GeolocationPermissions.Callback.class);

    processor.onGeolocationPermissionsShowPrompt("https://example.com", hidden);
    processor.onGeolocationPermissionsHidePrompt();
    shopifyCheckoutSheetKitModule.initiateGeolocationRequest(true);
    processor.onGeolocationPermissionsShowPrompt("https://other.example.com", current);
    shopifyCheckoutSheetKitModule.initiateGeolocationRequest(false);

    verifyNoInteractions(hidden);
    verify(current, only()).invoke("https://other.example.com", false, false);
  }

  @Test
  public void testCheckoutCancellationEmitsCloseWithoutPayload() {
    presentCheckout().onCheckoutCanceled();

    verify(mockEventEmitter, only()).emit("close", null);
  }

  @Test
  public void testCanProcessCheckoutCompletedEvents() {
    CustomCheckoutEventProcessor processor = new CustomCheckoutEventProcessor(mockContext, mockReactContext);

    CartInfo cartInfo = new CartInfo(new ArrayList<>(), new Price(), "cart-token");
    OrderDetails orderDetails = new OrderDetails(
        null, // billingAddress
        cartInfo,
        new ArrayList<>(), // deliveries
        "test@example.com", // email
        "order-123", // id
        new ArrayList<>(), // paymentMethods
        "+1234567890" // phone
    );

    CheckoutCompletedEvent completedEvent = new CheckoutCompletedEvent(orderDetails);

    processor.onCheckoutCompleted(completedEvent);

    assertEvent("completed",
        "{\"orderDetails\":{\"billingAddress\":null,\"cart\":{\"lines\":[],\"price\":{"
            + "\"discounts\":[],\"shipping\":null,\"subtotal\":null,\"taxes\":null,\"total\":null},"
            + "\"token\":\"cart-token\"},\"deliveries\":[],\"email\":\"test@example.com\","
            + "\"id\":\"order-123\",\"paymentMethods\":[],\"phone\":\"+1234567890\"}}");
  }

  @Test
  public void testCompletedCheckoutPreservesLinePricesDeliveryAndPaymentDetails() {
    MoneyV2 price = new MoneyV2(12.25, "CAD");
    CartLine line = new CartLine(List.of(), null, "variant-1", price, "product-1", 2, "Tea");
    Price totals = new Price(List.of(), null, null, null, new MoneyV2(24.50, "CAD"));
    CartInfo cart = new CartInfo(List.of(line), totals, "cart-token");
    DeliveryInfo delivery = new DeliveryInfo(new DeliveryDetails(null, null, "Standard"), "shipping");
    PaymentMethod payment = new PaymentMethod(Map.of("brand", "Visa", "lastDigits", "0123"), "creditCard");
    OrderDetails order = new OrderDetails(null, cart, List.of(delivery), null, "order-123", List.of(payment), null);

    presentCheckout().onCheckoutCompleted(new CheckoutCompletedEvent(order));

    assertEvent("completed", """
        {"orderDetails": {
          "id": "order-123", "email": null, "phone": null, "billingAddress": null,
          "cart": {
            "token": "cart-token",
            "lines": [{
              "title": "Tea", "quantity": 2, "merchandiseId": "variant-1", "productId": "product-1",
              "price": {"amount": 12.25, "currencyCode": "CAD"}, "image": null, "discounts": []
            }],
            "price": {
              "total": {"amount": 24.5, "currencyCode": "CAD"},
              "discounts": [], "shipping": null, "subtotal": null, "taxes": null
            }
          },
          "deliveries": [{
            "method": "shipping", "details": {"name": "Standard", "location": null, "additionalInfo": null}
          }],
          "paymentMethods": [{"type": "creditCard", "details": {"brand": "Visa", "lastDigits": "0123"}}]
        }}
        """);
  }

  /**
   * Errors
   */

  @Test
  public void testConfigurationErrorHasNoHttpStatus() {
    presentCheckout().onCheckoutFailed(new ConfigurationException(
        "Password required", ConfigurationException.STOREFRONT_PASSWORD_REQUIRED, false));

    assertEvent("error", """
        {"__typename":"ConfigurationError","message":"Password required",
         "code":"storefront_password_required","recoverable":false}
        """);
  }

  @Test
  public void testInternalErrorPreservesRecoveryAndCode() {
    presentCheckout().onCheckoutFailed(new CheckoutSheetKitException(
        "Renderer exited", CheckoutSheetKitException.RENDER_PROCESS_GONE, true));

    assertEvent("error", """
        {"__typename":"InternalError","message":"Renderer exited","code":"render_process_gone","recoverable":true}
        """);
  }

  @Test
  public void testUnrecognizedErrorRetainsNativeDetails() {
    presentCheckout().onCheckoutFailed(new CheckoutUnavailableException("Unavailable", "unavailable", false));

    assertEvent("error", """
        {"__typename":"UnknownError","message":"Unavailable","code":"unavailable","recoverable":false}
        """);
  }

  @Test
  public void testCanProcessCheckoutExpiredErrors() {
    CustomCheckoutEventProcessor processor = new CustomCheckoutEventProcessor(mockContext, mockReactContext);

    // Use minimal mocking - just enough to test the processing logic
    CheckoutExpiredException mockException = mock(CheckoutExpiredException.class);
    when(mockException.getErrorDescription()).thenReturn("Cart has expired");
    when(mockException.getErrorCode()).thenReturn("cart_expired");
    when(mockException.isRecoverable()).thenReturn(false);

    processor.onCheckoutFailed(mockException);

    verify(mockEventEmitter).emit(eq("error"), stringCaptor.capture());

    assertThat(stringCaptor.getValue())
        .contains("CheckoutExpiredError", "Cart has expired", "cart_expired", "\"recoverable\":false");
  }

  @Test
  public void testCanProcessClientErrors() {
    CustomCheckoutEventProcessor processor = new CustomCheckoutEventProcessor(mockContext, mockReactContext);

    ClientException mockException = mock(ClientException.class);
    when(mockException.getErrorDescription()).thenReturn("Customer account required");
    when(mockException.getErrorCode()).thenReturn("customer_account_required");
    when(mockException.isRecoverable()).thenReturn(true);

    processor.onCheckoutFailed(mockException);

    verify(mockEventEmitter).emit(eq("error"), stringCaptor.capture());

    assertThat(stringCaptor.getValue())
        .contains("CheckoutClientError", "Customer account required", "customer_account_required",
            "\"recoverable\":true");
  }

  @Test
  public void testCanProcessHttpErrors() {
    CustomCheckoutEventProcessor processor = new CustomCheckoutEventProcessor(mockContext, mockReactContext);

    HttpException mockException = mock(HttpException.class);
    when(mockException.getErrorDescription()).thenReturn("Not \"Found\"\nTry again");
    when(mockException.getErrorCode()).thenReturn("http_error");
    when(mockException.isRecoverable()).thenReturn(false);
    when(mockException.getStatusCode()).thenReturn(404);

    processor.onCheckoutFailed(mockException);

    assertEvent("error",
        "{\"__typename\":\"CheckoutHTTPError\",\"message\":\"Not \\\"Found\\\"\\nTry again\","
            + "\"code\":\"http_error\",\"statusCode\":404,\"recoverable\":false}");
  }

  /**
   * Integration
   */

  @Test
  public void testCompleteConfigurationAndEventFlow() {
    // Set up configuration
    JavaOnlyMap config = new JavaOnlyMap();
    config.putBoolean("preloading", true);
    config.putString("colorScheme", "dark");

    shopifyCheckoutSheetKitModule.setConfig(config);

    // Verify configuration was applied
    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getPreloading().getEnabled())
        .isTrue();
    assertThat(ShopifyCheckoutSheetKitModule.checkoutConfig.getColorScheme().getId())
        .isEqualTo("dark");

    // Test event processing with the configured module
    CustomCheckoutEventProcessor processor = new CustomCheckoutEventProcessor(mockContext, mockReactContext);

    PixelEvent event = new StandardPixelEvent("test", "page_viewed", "timestamp", EventType.STANDARD, null, null);
    processor.onWebPixelEvent(event);

    verify(mockEventEmitter).emit(eq("pixel"), any(String.class));
  }

  /**
   * Helpers
   */

  private CustomCheckoutEventProcessor presentCheckout() {
    String url = "https://example.com/checkout";
    ArgumentCaptor<CustomCheckoutEventProcessor> processor = ArgumentCaptor.forClass(CustomCheckoutEventProcessor.class);
    try (MockedStatic<ShopifyCheckoutSheetKit> kit = mockStatic(ShopifyCheckoutSheetKit.class)) {
      kit.when(() -> ShopifyCheckoutSheetKit.present(eq(url), same(mockComponentActivity), any()))
          .thenReturn(mockDialog);
      shopifyCheckoutSheetKitModule.present(url);
      verify(mockComponentActivity).runOnUiThread(runnableCaptor.capture());
      runnableCaptor.getValue().run();

      kit.verify(() -> ShopifyCheckoutSheetKit.present(eq(url), same(mockComponentActivity), processor.capture()));
      return processor.getValue();
    }
  }

  private void assertEvent(String name, String expectedJson) {
    verify(mockEventEmitter).emit(eq(name), stringCaptor.capture());
    assertThat(Json.Default.parseToJsonElement(stringCaptor.getValue()))
        .isEqualTo(Json.Default.parseToJsonElement(expectedJson));
  }

  private WritableMap getResolvedConfig() {
    PromiseMock promise = new PromiseMock();

    shopifyCheckoutSheetKitModule.getConfig(promise);

    return (WritableMap) promise.resolvedValue;
  }

  private JavaOnlyMap createValidLightColors() {
    JavaOnlyMap colors = new JavaOnlyMap();
    colors.putString("backgroundColor", BACKGROUND_COLOR);
    colors.putString("progressIndicator", PROGRESS_INDICATOR);
    colors.putString("headerBackgroundColor", HEADER_BACKGROUND_COLOR);
    colors.putString("headerTextColor", HEADER_TEXT_COLOR);
    return colors;
  }

  private JavaOnlyMap createValidDarkColors() {
    JavaOnlyMap colors = new JavaOnlyMap();
    colors.putString("backgroundColor", DARK_BACKGROUND_COLOR);
    colors.putString("progressIndicator", DARK_PROGRESS_INDICATOR);
    colors.putString("headerBackgroundColor", DARK_HEADER_BACKGROUND_COLOR);
    colors.putString("headerTextColor", DARK_HEADER_TEXT_COLOR);
    return colors;
  }

  private JavaOnlyMap createConfigWithAndroidColors(String colorScheme, JavaOnlyMap androidColors) {
    JavaOnlyMap colorsConfig = new JavaOnlyMap();
    colorsConfig.putMap("android", androidColors);

    JavaOnlyMap config = new JavaOnlyMap();
    config.putString("colorScheme", colorScheme);
    config.putMap("colors", colorsConfig);
    return config;
  }

  private static class PromiseMock implements Promise {
    public Object resolvedValue;
    public String rejectedCode;
    public String rejectedMessage;
    public Throwable rejectedThrowable;

    @Override
    public void resolve(Object value) {
      resolvedValue = value;
    }

    @Override
    public void reject(String code, String message) {
      rejectedCode = code;
      rejectedMessage = message;
    }

    @Override
    public void reject(String code, Throwable throwable) {
      rejectedCode = code;
      rejectedThrowable = throwable;
    }

    @Override
    public void reject(String code, String message, Throwable throwable) {
      rejectedCode = code;
      rejectedMessage = message;
      rejectedThrowable = throwable;
    }

    @Override
    public void reject(Throwable throwable) {
      rejectedThrowable = throwable;
    }

    @Override
    public void reject(Throwable throwable, WritableMap userInfo) {
      rejectedThrowable = throwable;
    }

    @Override
    public void reject(String code, WritableMap userInfo) {
      rejectedCode = code;
    }

    @Override
    public void reject(String code, Throwable throwable, WritableMap userInfo) {
      rejectedCode = code;
      rejectedThrowable = throwable;
    }

    @Override
    public void reject(String code, String message, WritableMap userInfo) {
      rejectedCode = code;
      rejectedMessage = message;
    }

    @Override
    public void reject(String code, String message, Throwable throwable, WritableMap userInfo) {
      rejectedCode = code;
      rejectedMessage = message;
      rejectedThrowable = throwable;
    }

    @Override
    public void reject(String message) {
      rejectedMessage = message;
    }
  }
}
