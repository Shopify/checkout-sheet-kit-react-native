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

package com.shopify.reactnative.checkoutsheetkit;

import android.app.Activity;
import androidx.activity.ComponentActivity;
import androidx.annotation.NonNull;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.ReactContextBaseJavaModule;
import com.facebook.react.bridge.ReactMethod;
import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.Promise;
import com.facebook.react.bridge.ReadableArray;
import com.facebook.react.bridge.ReadableMap;
import com.facebook.react.bridge.ReadableType;
import com.facebook.react.bridge.WritableMap;
import com.facebook.react.module.annotations.ReactModule;
import com.facebook.react.turbomodule.core.interfaces.TurboModule;
import com.shopify.checkoutsheetkit.*;

import java.util.HashMap;
import java.util.Map;

@ReactModule(name = ShopifyCheckoutSheetKitModule.NAME)
public class ShopifyCheckoutSheetKitModule extends ReactContextBaseJavaModule implements TurboModule {

  public static final String NAME = "ShopifyCheckoutSheetKit";

  public static Configuration checkoutConfig = new Configuration();

  private final ReactApplicationContext reactContext;

  private CheckoutSheetKitDialog checkoutSheet;

  private CustomCheckoutEventProcessor checkoutEventProcessor;

  public ShopifyCheckoutSheetKitModule(ReactApplicationContext reactContext) {
    super(reactContext);

    this.reactContext = reactContext;

    ShopifyCheckoutSheetKit.configure(configuration -> {
      configuration.setPlatform(Platform.REACT_NATIVE);
      checkoutConfig = configuration;
    });
  }

  @NonNull
  @Override
  public String getName() {
    return NAME;
  }

  @Override
  public Map<String, Object> getConstants() {
    final Map<String, Object> constants = new HashMap<>();
    constants.put("version", ShopifyCheckoutSheetKit.version);
    return constants;
  }

  @ReactMethod
  public void addListener(String eventName) {
    // No-op but required for RN to register module
  }

  @ReactMethod
  public void removeListeners(double count) {
    // No-op but required for RN to register module
  }

  @ReactMethod
  public void present(String checkoutURL) {
    Activity currentActivity = getReactApplicationContext().getCurrentActivity();
    if (currentActivity instanceof ComponentActivity) {
      checkoutEventProcessor = new CustomCheckoutEventProcessor(currentActivity, this.reactContext);
      currentActivity.runOnUiThread(() -> {
        checkoutSheet = ShopifyCheckoutSheetKit.present(checkoutURL, (ComponentActivity) currentActivity,
            checkoutEventProcessor);
      });
    }
  }

  @ReactMethod
  public void dismiss() {
    if (checkoutSheet != null) {
      checkoutSheet.dismiss();
      checkoutSheet = null;
    }
  }

  @ReactMethod
  public void preload(String checkoutURL) {
    Activity currentActivity = getReactApplicationContext().getCurrentActivity();

    if (currentActivity instanceof ComponentActivity) {
      ShopifyCheckoutSheetKit.preload(checkoutURL, (ComponentActivity) currentActivity);
    }
  }

  @ReactMethod
  public void invalidateCache() {
    ShopifyCheckoutSheetKit.invalidate();
  }

  @ReactMethod
  public void getConfig(Promise promise) {
    WritableMap resultConfig = Arguments.createMap();

    resultConfig.putBoolean("preloading", checkoutConfig.getPreloading().getEnabled());
    resultConfig.putString("colorScheme", colorSchemeToString(checkoutConfig.getColorScheme()));
    resultConfig.putString("logLevel", logLevelToString(checkoutConfig.getLogLevel()));

    promise.resolve(resultConfig);
  }

  @ReactMethod
  public void setConfig(ReadableMap config) {
    ShopifyCheckoutSheetKit.configure(configuration -> {
      if (config.hasKey("preloading")) {
        configuration.setPreloading(new Preloading(config.getBoolean("preloading")));
      }

      if (config.hasKey("logLevel")) {
        LogLevel logLevel = getLogLevel(config.getString("logLevel"));
        configuration.setLogLevel(logLevel);
      } else {
        configuration.setLogLevel(LogLevel.ERROR);
      }

      String schemeName = config.hasKey("colorScheme") ? config.getString("colorScheme") : null;
      ReadableMap androidColors = getColorMap(getColorMap(config, "colors"), "android");
      if (schemeName != null || androidColors != null) {
        ColorScheme scheme = schemeName != null ? getColorScheme(schemeName) : configuration.getColorScheme();
        configuration.setColorScheme(withColorOverrides(scheme, androidColors));
      }

      checkoutConfig = configuration;
    });
  }

  @ReactMethod
  public void configureAcceleratedCheckouts(
      String storefrontDomain,
      String storefrontAccessToken,
      String customerEmail,
      String customerPhoneNumber,
      String customerAccessToken,
      String applePayMerchantIdentifier,
      ReadableArray applyPayContactFields,
      ReadableArray supportedShippingCountries,
      Promise promise) {
    // Accelerated checkouts not supported on Android
    promise.resolve(false);
  }

  @ReactMethod
  public void isAcceleratedCheckoutAvailable(Promise promise) {
    // Accelerated checkouts not supported on Android
    promise.resolve(false);
  }

  @ReactMethod
  public void isApplePayAvailable(Promise promise) {
    // Apple Pay not available on Android
    promise.resolve(false);
  }

  @ReactMethod
  public void initiateGeolocationRequest(boolean allow) {
    if (checkoutEventProcessor != null) {
      checkoutEventProcessor.invokeGeolocationCallback(allow);
    }
  }

  // Private

  private ColorScheme getColorScheme(String colorScheme) {
    switch (colorScheme) {
      case "web_default":
        return new ColorScheme.Web();
      case "light":
        return new ColorScheme.Light();
      case "dark":
        return new ColorScheme.Dark();
      case "automatic":
      default:
        return new ColorScheme.Automatic();
    }
  }

  private String colorSchemeToString(ColorScheme colorScheme) {
    return colorScheme.getId();
  }

  private LogLevel getLogLevel(String logLevel) {
    if (logLevel == null) {
      return LogLevel.ERROR;
    }

    switch (logLevel.toLowerCase()) {
      case "debug":
        return LogLevel.DEBUG;
      default:
        return LogLevel.ERROR;
    }
  }

  private String logLevelToString(LogLevel logLevel) {
    if (logLevel == LogLevel.DEBUG) {
      return "debug";
    }
    return "error";
  }

  private ReadableMap getColorMap(ReadableMap config, String key) {
    if (config == null || !config.hasKey(key) || config.getType(key) != ReadableType.Map) {
      return null;
    }
    return config.getMap(key);
  }

  private Color parseColorFromConfig(ReadableMap config, String colorKey) {
    if (!config.hasKey(colorKey) || config.getType(colorKey) != ReadableType.String) {
      return null;
    }

    return parseColor(config.getString(colorKey));
  }

  private Colors createColorsFromConfig(ReadableMap config) {
    if (config == null) {
      return null;
    }

    Color webViewBackground = parseColorFromConfig(config, "backgroundColor");
    Color headerBackground = parseColorFromConfig(config, "headerBackgroundColor");
    Color headerFont = parseColorFromConfig(config, "headerTextColor");
    Color progressIndicator = parseColorFromConfig(config, "progressIndicator");
    Color closeButtonColor = parseColorFromConfig(config, "closeButtonColor");

    if (webViewBackground == null || progressIndicator == null || headerFont == null || headerBackground == null) {
      return null;
    }

    // A missing or null tint is optional. An invalid override rejects the palette.
    if (closeButtonColor == null && config.hasKey("closeButtonColor") && !config.isNull("closeButtonColor")) {
      return null;
    }

    return new Colors(webViewBackground, headerBackground, headerFont, progressIndicator, null, closeButtonColor);
  }

  private ColorScheme withColorOverrides(ColorScheme scheme, ReadableMap config) {
    if (scheme instanceof ColorScheme.Automatic) {
      Colors light = createColorsFromConfig(getColorMap(config, "light"));
      Colors dark = createColorsFromConfig(getColorMap(config, "dark"));
      return light != null && dark != null ? new ColorScheme.Automatic(light, dark) : scheme;
    }

    Colors colors = createColorsFromConfig(config);
    if (colors == null) {
      return scheme;
    }

    if (scheme instanceof ColorScheme.Light) {
      return new ColorScheme.Light(colors);
    } else if (scheme instanceof ColorScheme.Dark) {
      return new ColorScheme.Dark(colors);
    } else if (scheme instanceof ColorScheme.Web) {
      return new ColorScheme.Web(colors);
    }
    return scheme;
  }

  private Color parseColor(String colorStr) {
    try {
      colorStr = colorStr.replace("#", "");

      long color = Long.parseLong(colorStr, 16);

      if (colorStr.length() == 6) {
        // If alpha is not included, assume full opacity
        // "L" is not needed here on the end of the hex value
        color = color | 0xFF000000;
      }

      return new Color.SRGB((int) color);
    } catch (NumberFormatException e) {
      System.out.println("Warning: Invalid color string. Default color will be used.");
      return null;
    }
  }
}
