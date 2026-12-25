# TP 26 — Microservice observable et résilient (Actuator + Resilience4j)

**Cours :** Architecture Microservices — observabilité et résilience

**Objectif :** rendre un microservice **observable** (Actuator, métriques, health) et
**résilient** (circuit breaker + retry + fallback), puis **prouver** l'ouverture du circuit.

> Le lab (270) est protégé par connexion ; ce TP s'appuie sur son titre officiel :
> **« TP 26 : Microservice observable & résilient avec MySQL + Actuator + Profiles +
> Wait Strategy + Resilience4j + Multi-instances »**. La variante réalisée isole le cœur
> du sujet (résilience et observabilité) ; la persistance MySQL est simulée par un
> service amont en mémoire, pour rester exécutable sans base externe.

---

## Capture d'exécution

![Résilience](screenshots/tp26-resilience.png)

Le circuit passe de « réponse dégradée » à **OPEN** : au 12ᵉ appel, l'exception devient
`CallNotPermittedException` (l'appel distant n'est plus tenté).

---

## 1. Architecture du TP

```
   /api/appel ──▶ ClientResilient ──▶ ServiceAmont
                        │                    │
                        │ @CircuitBreaker    ├─ Mode.OK    → "reponse OK"
                        │ @Retry             ├─ Mode.LENT  → 400 ms
                        │ fallbackMethod     └─ Mode.PANNE → IllegalStateException
                        ▼
                 "service degrade"
```

| Composant | Rôle |
|---|---|
| `ServiceAmont` | simule l'appel à un autre microservice (OK / LENT / PANNE) |
| `ClientResilient` | applique `@CircuitBreaker` + `@Retry` + fallback |
| `PiloteController` | `/api/mode/{mode}` et `/api/appel` pour piloter la démonstration |
| Actuator | `/actuator/health`, `/actuator/metrics`, `/actuator/circuitbreakers` |

## 2. Configuration Resilience4j

```properties
resilience4j.circuitbreaker.instances.amont.sliding-window-size=10
resilience4j.circuitbreaker.instances.amont.failure-rate-threshold=50
resilience4j.circuitbreaker.instances.amont.wait-duration-in-open-state=5s
resilience4j.circuitbreaker.instances.amont.permitted-number-of-calls-in-half-open-state=2
resilience4j.retry.instances.amont.max-attempts=3
resilience4j.retry.instances.amont.wait-duration=200ms
```

| Paramètre | Rôle |
|---|---|
| `sliding-window-size` | nombre d'appels observés avant décision |
| `failure-rate-threshold` | % d'échecs qui ouvre le circuit |
| `wait-duration-in-open-state` | temps avant passage en `HALF_OPEN` (essai) |
| `permitted-number-of-calls-in-half-open-state` | appels test en `HALF_OPEN` |

États du circuit :

```
CLOSED ──(taux d'echec > seuil)──▶ OPEN ──(attente ecoulee)──▶ HALF_OPEN
  ▲                                                               │
  └─────────(essais reussis)───────────────────────────────────────┘
                              (essai rate) ──▶ OPEN
```

## 3. Résultats observés en réel

| Étape | Réponse |
|---|---|
| mode OK | `{"reponse":"reponse OK","mode":"OK"}` |
| mode PANNE, appels 1-10 | `"service degrade (raison : IllegalStateException)"` |
| mode PANNE, appel 12 | `"service degrade (raison : CallNotPermittedException)"` |

`/actuator/circuitbreakers` :

```json
{"circuitBreakers":{"amont":{"failureRate":"90.0%","bufferedCalls":10,"failedCalls":9,
 "notPermittedCalls":3,"state":"OPEN"}}}
```

Deux observations importantes :

* **`fallbackMethod` sert toujours du contenu** : l'utilisateur ne reçoit jamais un 500.
* **`CallNotPermittedException`** est la preuve que l'appel distant n'est **plus tenté** :
  c'est la protection réelle (le service en panne n'est plus martelé).

## 4. Vérifications

```
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Cas couverts : appel nominal, réponse dégradée en panne, ouverture effective du circuit
après 12 appels, exposition des endpoints Actuator (health, metrics, circuitbreakers).

## 5. Pièges

| Piège | Conséquence | Correctif |
|---|---|---|
| `@CircuitBreaker` sans Spring AOP | annotation ignorée **silencieusement** | `spring-boot-starter-aop` |
| fallback de mauvaise signature | erreur au démarrage | même type de retour + `Throwable` en paramètre |
| retry + circuit breaker combinés | le retry multiplie les échecs et **ouvre le circuit plus vite** | c'est le comportement voulu ici ; régler `max-attempts` en conséquence |
| health « UP » avec circuit ouvert | `health` global ne reflète pas le circuit | `register-health-indicator=true` + lire `/actuator/health` en détail |

## 6. Ce qu'il faut retenir

* **Observabilité** : Actuator expose santé, métriques et état des composants ; les
  compteurs Resilience4j sont exploitables par Prometheus (`/actuator/prometheus` en profil
  `observable`).
* **Résilience** : le circuit breaker n'améliore pas le service en panne ; il **protège
  le reste du système** en arrêtant d'envoyer du trafic inutile, et donne le temps à la
  dépendance de récupérer.
* **Dégradation** : une réponse dégradée explicite est presque toujours préférable à une
  erreur, à condition de la **signaler** (métrique, log) pour l'exploitation.