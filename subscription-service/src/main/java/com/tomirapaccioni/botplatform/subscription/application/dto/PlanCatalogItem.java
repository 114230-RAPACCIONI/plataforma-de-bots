package com.tomirapaccioni.botplatform.subscription.application.dto;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.util.List;

/**
 * Item del catálogo público de planes. Pensado para que la landing y cualquier
 * cliente externo no autenticado pueda mostrar precios + features sin tener
 * que duplicar la información hardcodeada en el frontend.
 *
 * Single-source-of-truth: el precio y los límites salen del enum {@link SubscriptionPlan}.
 * Features son strings de marketing que viven acá para que producto/marketing los
 * pueda iterar sin tocar el dominio.
 */
@Value
@Builder
public class PlanCatalogItem {

    /** Identificador del plan (igual al valor del enum). */
    String id;

    /** Nombre display ("Free", "Starter"...). */
    String name;

    /** Precio mensual. Siempre en USD por convención del producto. */
    BigDecimal price;

    /** Moneda ISO 4217 (siempre "USD" hoy, pero queda explícito para evitar ambigüedad en landing). */
    String currency;

    /** Límite de bots; -1 = ilimitado. */
    int botLimit;

    /** Límite de mensajes por mes; -1 = ilimitado. */
    int messageLimit;

    /** Si es el plan recomendado/destacado. */
    boolean featured;

    /** Badge opcional ("Popular", "Mejor valor"...). */
    String badge;

    /** Features de marketing listadas en la card. */
    List<String> features;

    /** Texto del botón principal. */
    String ctaText;

    public static PlanCatalogItem from(SubscriptionPlan plan) {
        return switch (plan) {
            case FREE -> PlanCatalogItem.builder()
                    .id(plan.name())
                    .name("Free")
                    .price(plan.getPrice())
                    .currency("USD")
                    .botLimit(plan.getBotLimit())
                    .messageLimit(plan.getMessageLimit())
                    .featured(false)
                    .badge(null)
                    .features(List.of(
                            "1 bot",
                            "100 mensajes/mes",
                            "Canal Web",
                            "Soporte por email"
                    ))
                    .ctaText("Comenzar gratis")
                    .build();
            case STARTER -> PlanCatalogItem.builder()
                    .id(plan.name())
                    .name("Starter")
                    .price(plan.getPrice())
                    .currency("USD")
                    .botLimit(plan.getBotLimit())
                    .messageLimit(plan.getMessageLimit())
                    .featured(false)
                    .badge(null)
                    .features(List.of(
                            "3 bots",
                            "1.000 mensajes/mes",
                            "WhatsApp + Telegram + Web",
                            "Analytics básico",
                            "Soporte estándar"
                    ))
                    .ctaText("Comenzar")
                    .build();
            case PROFESSIONAL -> PlanCatalogItem.builder()
                    .id(plan.name())
                    .name("Professional")
                    .price(plan.getPrice())
                    .currency("USD")
                    .botLimit(plan.getBotLimit())
                    .messageLimit(plan.getMessageLimit())
                    .featured(true)
                    .badge("Popular")
                    .features(List.of(
                            "10 bots",
                            "10.000 mensajes/mes",
                            "Todos los canales",
                            "Analytics avanzado",
                            "Webhooks + integraciones",
                            "Soporte prioritario"
                    ))
                    .ctaText("Comenzar")
                    .build();
            case ENTERPRISE -> PlanCatalogItem.builder()
                    .id(plan.name())
                    .name("Enterprise")
                    .price(plan.getPrice())
                    .currency("USD")
                    .botLimit(plan.getBotLimit())
                    .messageLimit(plan.getMessageLimit())
                    .featured(false)
                    .badge(null)
                    .features(List.of(
                            "Bots ilimitados",
                            "Mensajes ilimitados",
                            "SLA garantizado",
                            "Soporte dedicado",
                            "Onboarding personalizado",
                            "Desarrollo a medida"
                    ))
                    .ctaText("Contactar")
                    .build();
        };
    }
}
