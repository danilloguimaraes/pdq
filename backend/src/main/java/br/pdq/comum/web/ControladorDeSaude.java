package br.pdq.comum.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Verificação de saúde para o orquestrador (Nomad/Consul): responde 200 sem sessão e sem dado. Passa pelo filtro de
 * {@code Host}, então o orquestrador envia o {@code Host} permitido.
 */
@RestController
class ControladorDeSaude {

    @GetMapping("/saude")
    Map<String, String> saude() {
        return Map.of("status", "ok");
    }
}
