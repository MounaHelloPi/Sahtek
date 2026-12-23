package com.sahtek.orders;

import java.util.ArrayList;
import java.util.List;

/** Corps de commande des tests : une grosse quantité est répartie en boîtes de 10 (plafond de la caisse). */
public final class OrderJson {

    private OrderJson() {}

    public static String of(String portionId, int quantity) {
        List<String> boxes = new ArrayList<>();
        for (int left = quantity; left > 0; left -= 10) {
            boxes.add("{\"items\":[{\"portionId\":\"%s\",\"quantity\":%d}]}".formatted(portionId, Math.min(left, 10)));
        }
        return "{\"boxes\":[" + String.join(",", boxes) + "]}";
    }
}
