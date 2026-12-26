package com.sahtek.kitchen;

import com.sahtek.access.RequiresRole;
import com.sahtek.access.Role;
import com.sahtek.kitchen.KitchenViews.OrderView;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** API des commandes à préparer (cuisine, opérateur, administrateur). Aucun stock, aucun lot. */
@RestController
@RequestMapping("/api/kitchen")
@RequiresRole(Role.CUISINE)
public class KitchenController {

    private final KitchenService kitchen;

    public KitchenController(KitchenService kitchen) {
        this.kitchen = kitchen;
    }

    /** Commandes à préparer (reçues ou en préparation), de la plus ancienne à la plus récente ; {@code scope=all} : toutes les étapes. */
    @GetMapping("/orders")
    public List<OrderView> orders(@RequestParam(defaultValue = "todo") String scope) {
        return "all".equals(scope) ? kitchen.allOrders(true) : kitchen.orders();
    }

    /** Étape suivante : {@code start} (en préparation) ou {@code handed} (remise). */
    @PostMapping("/orders/{orderId}/{step:start|handed}")
    @ResponseStatus(HttpStatus.CREATED)
    public void orderStep(@PathVariable String orderId, @PathVariable String step) {
        kitchen.orderStep(orderId, step);
    }

    /** « Prête » : remise au livreur ou appel du client. */
    @PostMapping("/orders/{orderId}/ready")
    @ResponseStatus(HttpStatus.CREATED)
    public void orderReady(@PathVariable String orderId) {
        kitchen.orderReady(orderId);
    }
}
