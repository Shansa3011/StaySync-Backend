# Local application configuration

Supply these environment variables before running the Spring Boot application. Do not put real credentials in tracked files or command history.

| Environment variable | Value |
| --- | --- |
| `DB_URL` | PostgreSQL JDBC URL (defaults to `jdbc:postgresql://localhost:5432/airbnb`) |
| `DB_USERNAME` | PostgreSQL username |
| `DB_PASSWORD` | PostgreSQL password |
| `JWT_SECRET_KEY` | Random JWT signing secret; use at least 32 bytes of cryptographically secure randomness |
| `STRIPE_SECRET_KEY` | Stripe API secret key for the intended environment |
| `STRIPE_WEBHOOK_SECRET` | Stripe webhook endpoint signing secret |

In IntelliJ IDEA, configure the variables in **Run → Edit Configurations → Environment variables** for the Spring Boot run configuration. Use test-mode Stripe credentials for local development.

An optional local alternative is an ignored `config/application-local.properties` file containing the corresponding Spring properties. Activate the `local` profile when running the application. Keep the file outside `src/main/resources` so it is not packaged into the application JAR. Spring Boot does not automatically load `.env` files, so a `.env` file alone is not enough.

Never commit the local configuration file, real signing secrets, or database passwords. Rotate any credential that was previously committed before reusing it.
