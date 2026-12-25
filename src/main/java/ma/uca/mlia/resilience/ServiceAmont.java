package ma.uca.mlia.resilience;

import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

/**
 * Simule un service amont (autre microservice) qui peut echouer ou ralentir.
 * On peut pilote son comportement via /pilote pour observer Resilience4j.
 */
@Component
public class ServiceAmont {

    public enum Mode { OK, LENT, PANNE }

    private volatile Mode mode = Mode.OK;
    private final AtomicInteger appels = new AtomicInteger();

    public void setMode(Mode mode) {
        this.mode = mode;
    }

    public Mode getMode() {
        return mode;
    }

    public int appels() {
        return appels.get();
    }

    /** Appel distant simule. */
    public String repondre() {
        appels.incrementAndGet();
        switch (mode) {
            case PANNE -> throw new IllegalStateException("Service amont en panne");
            case LENT -> {
                try {
                    Thread.sleep(400);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return "reponse lente";
            }
            default -> {
                return "reponse OK";
            }
        }
    }
}