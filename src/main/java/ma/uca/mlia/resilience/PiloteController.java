package ma.uca.mlia.resilience;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Controle de demonstration : etat du service amont et appels proteges. */
@RestController
@RequestMapping("/api")
public class PiloteController {

    private final ServiceAmont amont;
    private final ClientResilient client;

    public PiloteController(ServiceAmont amont, ClientResilient client) {
        this.amont = amont;
        this.client = client;
    }

    @GetMapping("/mode/{mode}")
    public Map<String, String> mode(@PathVariable String mode) {
        amont.setMode(ServiceAmont.Mode.valueOf(mode.toUpperCase()));
        return Map.of("mode", amont.getMode().name());
    }

    @GetMapping("/appel")
    public Map<String, Object> appel() {
        return Map.of(
                "reponse", client.appeler(),
                "appelsAmont", amont.appels(),
                "mode", amont.getMode().name());
    }
}