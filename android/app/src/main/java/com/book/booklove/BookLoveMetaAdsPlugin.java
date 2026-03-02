package com.book.booklove;

import android.os.Bundle;
import android.util.Log;
import com.facebook.appevents.AppEventsLogger;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.Iterator;
import org.json.JSONObject;

@CapacitorPlugin(name = "BookLoveMetaAds")
public class BookLoveMetaAdsPlugin extends Plugin {
    private static final String TAG = "BookLoveMetaAds";
    private AppEventsLogger logger;

    @Override
    public void load() {
        logger = AppEventsLogger.newLogger(getContext());
    }

    @PluginMethod
    public void logEvent(PluginCall call) {
        String eventName = call.getString("name", "").trim();
        if (eventName.isEmpty()) {
            call.reject("missing_event_name");
            return;
        }

        try {
            if (logger == null) {
                logger = AppEventsLogger.newLogger(getContext());
            }
            Bundle params = toBundle(call.getObject("parameters"));
            Double valueToSum = call.getDouble("valueToSum");
            if (valueToSum != null) {
                logger.logEvent(eventName, valueToSum, params);
            } else if (!params.isEmpty()) {
                logger.logEvent(eventName, params);
            } else {
                logger.logEvent(eventName);
            }
            call.resolve();
        } catch (Exception e) {
            Log.w(TAG, "Failed to log Meta event: " + eventName, e);
            call.reject("log_event_failed");
        }
    }

    @PluginMethod
    public void setUserId(PluginCall call) {
        try {
            String userId = call.getString("userId", "").trim();
            if (userId.isEmpty()) {
                AppEventsLogger.clearUserID();
            } else {
                AppEventsLogger.setUserID(userId);
            }
            call.resolve();
        } catch (Exception e) {
            Log.w(TAG, "Failed to set Meta user id", e);
            call.reject("set_user_id_failed");
        }
    }

    @PluginMethod
    public void flush(PluginCall call) {
        try {
            if (logger == null) {
                logger = AppEventsLogger.newLogger(getContext());
            }
            logger.flush();
            call.resolve();
        } catch (Exception e) {
            Log.w(TAG, "Failed to flush Meta events", e);
            call.reject("flush_failed");
        }
    }

    private Bundle toBundle(JSObject raw) {
        Bundle bundle = new Bundle();
        if (raw == null) return bundle;
        Iterator<String> keys = raw.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object value = raw.opt(key);
            if (value == null || value == JSONObject.NULL) {
                continue;
            }
            if (value instanceof Boolean) {
                bundle.putBoolean(key, (Boolean) value);
            } else if (value instanceof Integer) {
                bundle.putInt(key, (Integer) value);
            } else if (value instanceof Long) {
                bundle.putLong(key, (Long) value);
            } else if (value instanceof Float) {
                bundle.putFloat(key, (Float) value);
            } else if (value instanceof Double) {
                bundle.putDouble(key, (Double) value);
            } else if (value instanceof Number) {
                bundle.putDouble(key, ((Number) value).doubleValue());
            } else if (value instanceof String) {
                bundle.putString(key, (String) value);
            } else {
                bundle.putString(key, String.valueOf(value));
            }
        }
        return bundle;
    }
}
