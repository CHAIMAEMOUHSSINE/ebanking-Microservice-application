package net.chaimae.creditservice.dto;

import jakarta.validation.constraints.Size;

public record CreditDecisionRequest(

        @Size(max = 100, message = "Le nom du conseiller ne peut pas dépasser 100 caractères")
        String advisorName,

        @Size(max = 500, message = "Le commentaire ne peut pas dépasser 500 caractères")
        String comment
) {
}
