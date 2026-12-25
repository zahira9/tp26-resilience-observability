# TP 26 — Microservice observable et résilient (Actuator + Resilience4j)

Microservice Spring Boot **observable** (Actuator, métriques, health) et **résilient**
(circuit breaker, retry, fallback), avec démonstration de l'ouverture du circuit.

📄 **Rapport : [docs/RAPPORT-TP26.md](docs/RAPPORT-TP26.md)**

## Aperçu

![Résilience](docs/screenshots/tp26-resilience.png)

## Lancer

```powershell
mvn clean verify            # 4 tests
java -jar target/tp26-resilience.jar

# pilotage
curl http://localhost:8102/api/mode/panne
curl http://localhost:8102/api/appel
curl http://localhost:8102/actuator/circuitbreakers
```

## Endpoints

| URL | Rôle |
|---|---|
| `/api/appel` | appel protégé (réponse ou dégradée) |
| `/api/mode/{ok\|lent\|panne}` | comportement du service amont simulé |
| `/actuator/health` | santé |
| `/actuator/circuitbreakers` | état des circuits |
| `/actuator/metrics` | métriques |

## Points clés

- `@CircuitBreaker(name="amont", fallbackMethod=…)` + `@Retry`
- ouverture à **50 %** d'échecs sur 10 appels ; `HALF_OPEN` après 5 s
- fallback : l'utilisateur ne reçoit jamais de 500
- `CallNotPermittedException` = preuve que l'appel distant n'est plus tenté
- `spring-boot-starter-aop` obligatoire (sinon l'annotation est ignorée)

## Validation

```
Tests run: 4, Failures: 0, Errors: 0  →  BUILD SUCCESS
```