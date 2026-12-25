package ma.uca.mlia.resilience;

import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;

/**
 * Appel du service amont protege par Resilience4j.
 *
 * - @CircuitBreaker "amont" : si >= 50 % d'echecs sur 10 appels, le circuit
 *   s'ouvre et les appels suivants sont rejetes immediatement (fallback).
 * - @Retry "amont" : quelques tentatives avant de renoncer.
 * - fallbackMethod : reponse degradee, pour que l'utilisateur obtienne toujours
 *   une reponse (mieux qu'une erreur 500).
 */
@Service
public class ClientResilient {

    private static final Logger log = LoggerFactory.getLogger(ClientResilient.class);

    private final ServiceAmont amont;

    public ClientResilient(ServiceAmont amont) {
        this.amont = amont;
    }

    @CircuitBreaker(name = "amont", fallbackMethod = "reponseDegradee")
    @Retry(name = "amont")
    public String appeler() {
        return amont.repondre();
    }

    /** Fallback : le service amont est en panne ou le circuit est ouvert. */
    public String reponseDegradee(Throwable erreur) {
        log.warn("Fallback declenche : {}", erreur.toString());
        return "service degrade (raison : " + erreur.getClass().getSimpleName() + ")";
    }
}