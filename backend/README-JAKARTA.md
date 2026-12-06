# Lumina - Backend Jakarta EE (WildFly)

## Prerequis (par personne)
- JDK 21, WildFly 34 ou plus recent (Jakarta EE 10), PostgreSQL avec la base `lumina` (scripts V1 puis V2).
- Driver JDBC PostgreSQL (.jar) telecharge depuis https://jdbc.postgresql.org

## 1. Configurer WildFly (une seule fois)
Suivre les commentaires de `wildfly/configure-datasource.cli`.
Chacun utilise son propre mot de passe, dans la variable d'environnement `DB_PASSWORD`.
Rien de secret n'est dans le projet.

## 2. Compiler et deployer
```
mvnw clean package          -> produit target/lumina.war
mvnw wildfly:deploy         -> deploie sur WildFly demarre (localhost:9990)
```
Autre methode : copier `target/lumina.war` dans `WILDFLY_HOME/standalone/deployments/`.

## 3. Tester
- http://localhost:8080/api/health      -> {"status":"ok","application":"Lumina"}
- http://localhost:8080/api/health/db   -> {"status":"ok","database":"lumina"}

## Correspondance Spring Boot -> Jakarta EE
| Spring Boot                      | Jakarta EE                                   |
|----------------------------------|----------------------------------------------|
| @SpringBootApplication           | @ApplicationPath("/api") + WildFly           |
| @RestController / @GetMapping    | @Path / @GET (JAX-RS)                        |
| application.properties (BD)      | datasource WildFly + persistence.xml         |
| @Service, @Autowired             | @ApplicationScoped, @Inject (CDI)            |
| Spring Data JpaRepository        | EntityManager (JPA)                          |
| @Scheduled                       | @Schedule (EJB Timer)                        |
| SecurityFilterChain              | filtre JAX-RS (ContainerRequestFilter), phase 2 |

## Phase 3
Modules Profil, Symptomes, Parcours, Rendez-vous, Tableau de bord : voir `README-PHASE3.md`.
