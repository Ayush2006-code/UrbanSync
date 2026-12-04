# Build and deployment

## Requirements

| Software | Version | Check |
|---|---|---|
| JDK | 21 (LTS) | `java -version` |
| Maven | 3.9+ | `mvn -version` |
| MySQL Server | 8.0.16+ (8.4 LTS fine) | `mysql --version` |
| Apache Tomcat | 10.1.x | `bin\version.bat` |

Tomcat 10.1 implements Jakarta Servlet 6.0 (`jakarta.servlet.*`). Do **not** use Tomcat 9 (old `javax.*` namespace) — the application would not start there.

On Windows, after installing the JDK and Maven, make sure `JAVA_HOME` points to the JDK folder and that `%JAVA_HOME%\bin` and Maven's `bin` folder are on `Path` (System Properties → Environment Variables). Open a **new** Command Prompt afterwards.

## 1. Build

```bat
cd C:\path\to\UrbanSync
mvn clean package
```

Result: `target\urbansync.war` (plus the exploded folder `target\urbansync\`). The servlet API is `provided` (Tomcat supplies it) and is not bundled; MySQL Connector/J, HikariCP, SLF4J-JDK14 and Bouncy Castle are bundled in `WEB-INF\lib`.

## 2. Database

Follow `database/README.md` (two commands). Note the password you chose for `urbansync_app`.

## 3. Configuring Tomcat

The application reads its settings from **environment variables of the Tomcat process** (or JVM system properties, or a properties file). Environment variables you type with `set` in one Command Prompt are **not** visible in another window or to a Tomcat Windows service, so use one of these reliable methods:

**Option A — `setenv.bat` (recommended for local Tomcat started with `startup.bat`)**

1. Copy `deploy\setenv.bat.example` to `<TOMCAT>\bin\setenv.bat`.
2. Edit the values:

```bat
set "URBANSYNC_DB_URL=jdbc:mysql://localhost:3306/urbansync"
set "URBANSYNC_DB_USER=urbansync_app"
set "URBANSYNC_DB_PASSWORD=the password from 00_create_database.sql"
set "URBANSYNC_ENV=development"
```

`startup.bat` and `catalina.bat` run `setenv.bat` automatically. (If your password contains `%`, write it as `%%`.)

**Option B — Tomcat installed as a Windows service:** run `<TOMCAT>\bin\tomcat10w.exe` → *Java* tab → *Java Options*, add one line per setting:

```
-Durbansync.db.url=jdbc:mysql://localhost:3306/urbansync
-Durbansync.db.user=urbansync_app
-Durbansync.db.password=...
```

then restart the service.

**Option C — properties file:** copy `deploy\urbansync.properties.example` to a folder outside the project (e.g. `C:\urbansync\urbansync.properties`), fill it in, and set only `URBANSYNC_CONFIG_FILE=C:\urbansync\urbansync.properties` with option A or B.

| Variable | Required | Meaning |
|---|---|---|
| `URBANSYNC_DB_URL` | yes | `jdbc:mysql://host:port/database` |
| `URBANSYNC_DB_USER` / `URBANSYNC_DB_PASSWORD` | yes | Database account |
| `URBANSYNC_ENV` | no | `development` (default) or `production` |
| `URBANSYNC_BASE_URL` | production | Public URL used in password-reset links |
| `URBANSYNC_DB_POOL_SIZE` | no | 2–50, default 10 |
| `URBANSYNC_SIM_THREADS` | no | 1–16, default 2–4 depending on CPUs |
| `URBANSYNC_SECURE_COOKIES` | no | Overrides the default (on in production) |
| `URBANSYNC_CONFIG_FILE` | no | Path to a properties file with the same keys |

If anything is missing or the database is unreachable, every page shows a **"UrbanSync is not ready yet"** page that names the problem (never the password). The application retries every 15 seconds, so fixing MySQL is enough — no redeploy needed.

## 4. Deploy locally

```bat
copy target\urbansync.war "C:\apache-tomcat-10.1.x\webapps\"
cd "C:\apache-tomcat-10.1.x\bin"
startup.bat
```

Open <http://localhost:8080/urbansync/> and sign in (demo accounts: `database/README.md`). Health check: <http://localhost:8080/urbansync/api/health>.

Logs: `<TOMCAT>\logs\catalina.<date>.log` (startup messages, reset links in development mode). Stop with `shutdown.bat`. To redeploy, stop Tomcat, delete `webapps\urbansync` and `webapps\urbansync.war`, copy the new WAR, start again.

The application uses only relative / context-aware URLs, so it also works under another context path (rename the WAR) or as `ROOT.war`.

## 5. Live (production) deployment

A live deployment needs **a publicly reachable application host** and **a database reachable from that host**. `localhost` on your PC is not a production database.

### 5a. Hosted MySQL

Any managed MySQL 8 service works (for example Aiven for MySQL, Railway MySQL, DigitalOcean Managed MySQL, AWS RDS, Azure Database for MySQL). Create a database named `urbansync`, then from your PC:

```bat
mysql -h <host> -P <port> -u <admin-user> -p --ssl-mode=REQUIRED urbansync < database\init_production.sql
mysql -h <host> -P <port> -u <admin-user> -p --ssl-mode=REQUIRED urbansync < database\05_verification.sql
```

`init_production.sql` loads the schema and the demo city **without demo accounts**; then create your first administrator (`database/README.md` → *Creating real accounts*). The admin check in `05_verification.sql` will fail until you do. Use a JDBC URL with TLS, e.g.

```
jdbc:mysql://<host>:<port>/urbansync?sslMode=REQUIRED
```

Some providers (or `init_production.sql`'s `SOURCE` lines) require the client to run from the project root — same as locally.

### 5b. Application host

**Option 1 — any host that builds a Dockerfile** (Render, Railway, Fly.io, a VPS with Docker): point it at your GitHub repository. The included `Dockerfile` builds the WAR with Maven (running the unit tests) and runs it on Tomcat 10.1 / Java 21. Set these environment variables in the host's dashboard:

```
URBANSYNC_DB_URL=jdbc:mysql://<host>:<port>/urbansync?sslMode=REQUIRED
URBANSYNC_DB_USER=...
URBANSYNC_DB_PASSWORD=...
URBANSYNC_ENV=production
URBANSYNC_BASE_URL=https://<your-app-domain>/urbansync
```

The app is then at `https://<your-app-domain>/urbansync/`; health check path `/urbansync/api/health`.

**Option 2 — a Linux VM** (Ubuntu 24.04): install `openjdk-21-jre-headless`, download Tomcat 10.1, copy `deploy/setenv.sh.example` to `<TOMCAT>/bin/setenv.sh` (mode 750, owned by the Tomcat user), copy the WAR to `webapps/`, run Tomcat as a systemd service, and put Nginx or Caddy in front for HTTPS (Let's Encrypt).

### Production checklist

- `URBANSYNC_ENV=production` (demo accounts blocked, Secure cookies, no reset links in logs).
- HTTPS in front of Tomcat; `URBANSYNC_BASE_URL` set to the HTTPS address.
- The database account used by the app has only `SELECT, INSERT, UPDATE, DELETE` on `urbansync`.
- `04_demo_users.sql` never loaded; real admin created with `HashPasswordTool`.
- Database backups enabled at the provider.
- Secrets only in the host's environment settings, never in Git.

## Troubleshooting

| Symptom | Cause / fix |
|---|---|
| "Missing required configuration: URBANSYNC_DB_URL…" | Tomcat did not receive the variables — use `setenv.bat` or service Java options, then restart Tomcat |
| "Cannot connect to the database… Access denied" | Wrong user/password, or the user lacks access to `urbansync` |
| "Connected to MySQL, but the UrbanSync tables were not found" | Run `database\init_all.sql` |
| `ClassNotFoundException: jakarta.servlet…` / 404 for every page | Deployed on Tomcat 9 — use Tomcat 10.1 |
| Sign-in shows "session token is missing or out of date" | Page was open across a restart; reload the page |
| Dates in charts are off by a day | MySQL server and Tomcat run in different time zones; set both to the same zone |
