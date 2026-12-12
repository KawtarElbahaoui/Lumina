package com.lumina.backend.dto;

import jakarta.json.bind.annotation.JsonbNillable;

/** Reponse de POST .../messages : le message de la patiente et la reponse de l'assistant. */
@JsonbNillable
public class EchangeDto {
    public MessageDto question;
    public MessageDto reponse;
    /** true quand la demande a ete refusee parce qu'elle demandait un diagnostic, un pronostic ou un traitement. */
    public boolean refus;

    public static EchangeDto de(MessageDto question, MessageDto reponse, boolean refus) {
        EchangeDto d = new EchangeDto();
        d.question = question;
        d.reponse = reponse;
        d.refus = refus;
        return d;
    }
}
