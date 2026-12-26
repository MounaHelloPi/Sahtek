package com.sahtek.settings;

/** Clés des réglages à chaud : ce sont celles d'{@code application.yml}. */
public final class SettingKeys {
    public static final String CHECKOUT_CUTOFF = "sahtek.checkout.order-cutoff";
    public static final String CHECKOUT_DELIVERY_FEE = "sahtek.checkout.delivery-fee";
    public static final String CHECKOUT_PACKAGING = "sahtek.checkout.packaging-per-box";
    public static final String CHECKOUT_DELIVERY_ESTIMATE = "sahtek.checkout.delivery-estimate-minutes";
    public static final String CHECKOUT_PICKUP_ESTIMATE = "sahtek.checkout.pickup-estimate-minutes";
    public static final String CHECKOUT_MAX_BOXES = "sahtek.checkout.max-boxes-per-order";
    public static final String CHECKOUT_MAX_ITEMS = "sahtek.checkout.max-items-per-box";
    public static final String SAMI_ACCEPT = "sahtek.recommendation.sami.learning.accept-threshold";
    public static final String SAMI_CONFIRM = "sahtek.recommendation.sami.learning.confirm-threshold";
    public static final String SAMI_MAX_QUESTIONS = "sahtek.recommendation.sami.learning.max-questions-per-sentence";
    public static final String SAMI_MAX_CANDIDATES = "sahtek.recommendation.sami.learning.max-candidates-offered";
    public static final String SAMI_MIN_CLIENTS = "sahtek.recommendation.sami.learning.promotion.min-distinct-clients";
    public static final String SAMI_MIN_AGREEMENT = "sahtek.recommendation.sami.learning.promotion.min-agreement";
    public static final String RESTAURANT_PHONE = "sahtek.restaurant.phone";

    private SettingKeys() {}
}
