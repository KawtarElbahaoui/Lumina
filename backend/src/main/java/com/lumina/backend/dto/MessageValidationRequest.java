package com.lumina.backend.dto;

import jakarta.validation.constraints.NotNull;

public class MessageValidationRequest {
    /** true : la patiente valide cette synthese ; false : elle la refuse. */
    @NotNull
    public Boolean valide;
}
