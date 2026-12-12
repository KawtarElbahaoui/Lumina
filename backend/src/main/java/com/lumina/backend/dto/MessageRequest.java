package com.lumina.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public class MessageRequest {
    @NotBlank @Size(max = 2000)
    public String contenu;

    /**
     * Donnees que la patiente choisit de partager pour CE message : symptomes, rendez_vous, parcours.
     * Rien d'autre n'est jamais envoye a l'assistant.
     */
    @Size(max = 3)
    public List<@Pattern(regexp = "symptomes|rendez_vous|parcours", message = "partager : symptomes, rendez_vous ou parcours") String> partager;
}
