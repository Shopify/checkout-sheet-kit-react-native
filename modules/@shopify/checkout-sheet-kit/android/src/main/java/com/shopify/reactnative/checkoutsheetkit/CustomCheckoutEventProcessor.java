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

import android.content.Context;
import android.util.Log;
import android.webkit.GeolocationPermissions;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.shopify.checkoutsheetkit.*;
import com.facebook.react.modules.core.DeviceEventManagerModule;
import com.facebook.react.bridge.ReactApplicationContext;
import com.shopify.checkoutsheetkit.pixelevents.CustomPixelEvent;
import com.shopify.checkoutsheetkit.pixelevents.PixelEvent;
import com.shopify.checkoutsheetkit.pixelevents.StandardPixelEvent;
import com.shopify.checkoutsheetkit.lifecycleevents.CheckoutCompletedEvent;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import kotlin.Unit;
import kotlinx.serialization.SerializationException;
import kotlinx.serialization.json.Json;
import kotlinx.serialization.json.JsonElement;
import kotlinx.serialization.json.JsonKt;
import kotlinx.serialization.json.JsonObject;

import static kotlinx.serialization.json.JsonElementKt.JsonPrimitive;
import static kotlinx.serialization.json.JsonElementKt.getJsonObject;

public class CustomCheckoutEventProcessor extends DefaultCheckoutEventProcessor {
  private static final Json JSON = JsonKt.Json(Json.Default, builder -> {
    // Preserve the v3 bridge's explicit nulls, empty collections and boolean getter name.
    builder.setEncodeDefaults(true);
    builder.setNamingStrategy((descriptor, index, name) -> name.equals("isFirstOrder") ? "firstOrder" : name);
    return Unit.INSTANCE;
  });

  private final ReactApplicationContext reactContext;

  // Geolocation-specific variables

  private String geolocationOrigin;
  private GeolocationPermissions.Callback geolocationCallback;

  public CustomCheckoutEventProcessor(Context context, ReactApplicationContext reactContext) {
    super(context);
    this.reactContext = reactContext;
  }

  // Public methods

  public void invokeGeolocationCallback(boolean allow) {
    if (geolocationCallback != null) {
      boolean retainGeolocationForFutureRequests = false;
      geolocationCallback.invoke(geolocationOrigin, allow, retainGeolocationForFutureRequests);
      geolocationCallback = null;
    }
  }

  // Lifecycle events

  /**
   * This method is called when the checkout sheet webpage requests geolocation
   * permissions.
   *
   * Since the app needs to request permissions first before granting, we store
   * the callback and origin in memory and emit a "geolocationRequest" event to
   * the app. The app will then request the necessary geolocation permissions
   * and invoke the native callback with the result.
   *
   * @param origin   - The origin of the request
   * @param callback - The callback to invoke when the app requests permissions
   */
  @Override
  public void onGeolocationPermissionsShowPrompt(@NonNull String origin,
      @NonNull GeolocationPermissions.Callback callback) {

    // Store the callback and origin in memory. The kit will wait for the app to
    // request permissions first before granting.
    this.geolocationCallback = callback;
    this.geolocationOrigin = origin;

    JsonObject event = new JsonObject(Collections.singletonMap("origin", JsonPrimitive(origin)));
    sendEvent("geolocationRequest", event.toString());
  }

  @Override
  public void onGeolocationPermissionsHidePrompt() {
    super.onGeolocationPermissionsHidePrompt();

    // Reset the geolocation callback and origin when the prompt is hidden.
    this.geolocationCallback = null;
    this.geolocationOrigin = null;
  }

  @Override
  public void onWebPixelEvent(@NonNull PixelEvent event) {
    try {
      JsonElement pixel;
      if (event instanceof StandardPixelEvent) {
        pixel = JSON.encodeToJsonElement(StandardPixelEvent.Companion.serializer(), (StandardPixelEvent) event);
      } else if (event instanceof CustomPixelEvent) {
        pixel = JSON.encodeToJsonElement(CustomPixelEvent.Companion.serializer(), (CustomPixelEvent) event);
      } else {
        Log.e("ShopifyCheckoutSheetKit", "Unknown pixel event type");
        return;
      }

      // The native serializer uses lowercase names. JavaScript expects STANDARD and CUSTOM.
      Map<String, JsonElement> fields = new LinkedHashMap<>(getJsonObject(pixel));
      if (event.getType() != null) {
        fields.put("type", JsonPrimitive(event.getType().name()));
      }
      sendEvent("pixel", new JsonObject(fields).toString());
    } catch (SerializationException e) {
      Log.e("ShopifyCheckoutSheetKit", "Error processing pixel event", e);
    }
  }

  @Override
  public void onCheckoutFailed(CheckoutException checkoutError) {
    sendEvent("error", populateErrorDetails(checkoutError).toString());
  }

  @Override
  public void onCheckoutCanceled() {
    sendEvent("close", null);
  }

  @Override
  public void onCheckoutCompleted(@NonNull CheckoutCompletedEvent event) {
    try {
      sendEvent("completed", JSON.encodeToString(CheckoutCompletedEvent.Companion.serializer(), event));
    } catch (SerializationException e) {
      Log.e("ShopifyCheckoutSheetKit", "Error processing completed event", e);
    }
  }

  // Private

  private JsonObject populateErrorDetails(CheckoutException checkoutError) {
    Map<String, JsonElement> errorMap = new HashMap<>();
    errorMap.put("__typename", JsonPrimitive(getErrorTypeName(checkoutError)));
    errorMap.put("message", JsonPrimitive(checkoutError.getErrorDescription()));
    errorMap.put("recoverable", JsonPrimitive(checkoutError.isRecoverable()));
    errorMap.put("code", JsonPrimitive(checkoutError.getErrorCode()));

    if (checkoutError instanceof HttpException) {
      errorMap.put("statusCode", JsonPrimitive(((HttpException) checkoutError).getStatusCode()));
    }

    return new JsonObject(errorMap);
  }

  private String getErrorTypeName(CheckoutException error) {
    if (error instanceof CheckoutExpiredException) {
      return "CheckoutExpiredError";
    } else if (error instanceof ClientException) {
      return "CheckoutClientError";
    } else if (error instanceof HttpException) {
      return "CheckoutHTTPError";
    } else if (error instanceof ConfigurationException) {
      return "ConfigurationError";
    } else if (error instanceof CheckoutSheetKitException) {
      return "InternalError";
    } else {
      return "UnknownError";
    }
  }

  private void sendEvent(String name, @Nullable String data) {
    reactContext
        .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
        .emit(name, data);
  }
}
