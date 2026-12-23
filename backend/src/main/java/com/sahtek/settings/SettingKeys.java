package com.sahtek.settings;

/** Clés des réglages à chaud : ce sont celles d'{@code application.yml}. */
public final class SettingKeys {
    public static final String ENGINE_POLICY = "sahtek.engine.policy";
    public static final String ENGINE_SAFETY_MARGIN = "sahtek.engine.safety-margin-minutes";
    public static final String ENGINE_RATE_WINDOW = "sahtek.engine.rate-window-minutes";
    public static final String ENGINE_BATCH_HORIZON = "sahtek.engine.batch-horizon-minutes";
    public static final String KITCHEN_ESCALATION = "sahtek.kitchen.escalation-minutes";
    public static final String KITCHEN_MAX_QUALITY = "sahtek.kitchen.max-quality-minutes";
    public static final String KITCHEN_QUALITY_WARNING = "sahtek.kitchen.quality-warning-percent";
    public static final String CHECKOUT_CUTOFF = "sahtek.checkout.order-cutoff";
    public static final String CHECKOUT_DELIVERY_FEE = "sahtek.checkout.delivery-fee";
    public static final String CHECKOUT_PACKAGING = "sahtek.checkout.packaging-per-box";
    public static final String CHECKOUT_DELIVERY_ESTIMATE = "sahtek.checkout.delivery-estimate-minutes";
    public static final String CHECKOUT_PICKUP_ESTIMATE = "sahtek.checkout.pickup-estimate-minutes";
    public static final String CHECKOUT_MAX_BOXES = "sahtek.checkout.max-boxes-per-order";
    public static final String CHECKOUT_MAX_ITEMS = "sahtek.checkout.max-items-per-box";
    public static final String RESTAURANT_PHONE = "sahtek.restaurant.phone";

    private SettingKeys() {}
}
