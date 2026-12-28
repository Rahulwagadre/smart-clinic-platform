# Commands

Everything needed to run the project and look inside it. Copy a block, paste it, press Enter.

Two kinds of window are used on Windows:

- **PowerShell**, for Git, the website and the services without Docker. Use `npm.cmd`, because PowerShell blocks `npm`.
- **WSL**, for everything with Docker. Open it with `wsl -d ubuntu`, then go to the project under `/mnt/c/...`.

On Linux and Mac, use the WSL commands for everything, and `npm` in place of `npm.cmd`.

- [Which way to run it](#which-way-to-run-it)
- [Start and stop everything with monitoring](#start-and-stop-everything-with-monitoring)
- [Start only the database and Kafka, for coding](#start-only-the-database-and-kafka-for-coding)
- [Addresses](#addresses)
- [Containers](#containers)
- [Logs](#logs)
- [Kafka](#kafka)
- [Database](#database)
- [Monitoring](#monitoring)
- [Break something on purpose](#break-something-on-purpose)
- [Backups](#backups)
- [Tests](#tests)
- [Git](#git)
- [When something goes wrong](#when-something-goes-wrong)

## Which way to run it

| | With monitoring | For coding |
| --- | --- | --- |
| In Docker | Everything except the website | Only PostgreSQL and Kafka |
| Free memory needed | About 5 GB | Less |
| Good for | Seeing the whole system | Changing one service |

Both use port 8080, so run one at a time. Each has its own data.

## Start and stop everything with monitoring

**WSL, in the project folder:**

```bash
free -h                          # is there enough memory?
sudo service docker start        # only if "docker ps" cannot connect
./run-with-monitoring.sh         # build and start, prints the dashboard password
```

**PowerShell, in the project folder:**

```powershell
cd frontend\smart-clinic-ui
npm.cmd install                  # only the first time, or after an update
npm.cmd run dev
```

Stop the website with `Ctrl+C`, and the rest in WSL:

```bash
./run-with-monitoring.sh stop    # keeps all data
```

Start it again without building, for example the next day:

```bash
cd deploy
docker compose up -d
```

Show the dashboard password again (in the project folder):

```bash
grep GRAFANA_PASSWORD deploy/.env
```

## Start only the database and Kafka, for coding

**WSL, in the project folder:**

```bash
docker compose up -d
docker compose ps
```

**PowerShell, in the project folder:**

```powershell
.\run-local.cmd                  # builds and opens one window per part
```

On Linux and Mac, use `./run-local.sh`.

To stop, close the windows, then in WSL:

```bash
docker compose stop
```

Build without starting, in PowerShell:

```powershell
cd backend
.\mvnw.cmd -DskipTests package
```

## Addresses

| What | Address |
| --- | --- |
| Website | http://localhost:5173 |
| Dashboard (Grafana), user `admin` | http://localhost:3000 |
| Is the gateway alive? | http://localhost:8080/health |
| Numbers of the gateway, as Prometheus reads them | http://localhost:8080/actuator/prometheus |
| Sample logins, as JSON | http://localhost:8080/api/v1/auth/demo-accounts |

With `run-local`, each service also answers on its own port: identity 8085, scheduling 8081, patient 8084, billing 8083, notification 8082. With monitoring, only the gateway is open, as on the real server.

---

**From here on, all `docker compose` commands are for the setup with monitoring. Run them in WSL, in the `deploy` folder:**

```bash
cd deploy
```

## Containers

```bash
docker compose ps                        # what is running, and is it healthy?
docker compose ps --all                  # also the stopped ones
docker stats --no-stream                 # memory and CPU of each container

docker compose stop billing              # stop one part
docker compose start billing             # start it again
docker compose restart billing
docker compose exec billing sh           # look around inside, leave with "exit"
```

Names to use: `gateway`, `identity`, `scheduling`, `patient`, `billing`, `notification`, `postgres`, `kafka`, `caddy`, `backup`, `prometheus`, `alertmanager`, `grafana`, `node-exporter`, `postgres-exporter`.

`databases` shows "Exited". That is right, because it only creates the databases at the start.

```bash
docker images                            # which images exist, and how big are they?
docker volume ls                         # where the data lives
docker network inspect smart-clinic_default
docker system df                         # how much disk Docker uses
```

## Logs

```bash
docker compose logs --tail 100 scheduling
docker compose logs --follow scheduling              # live, stop with Ctrl+C
docker compose logs --since 10m gateway billing      # two parts, last 10 minutes
docker compose logs | grep "<request ID>"            # one click through all services
```

The request ID stands in square brackets in every log line of a request.

## Kafka

```bash
# All topics. Those ending in -dlt hold events that could not be handled.
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list

# How far has each service read? LAG is the number of events still waiting.
docker compose exec kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 \
  --describe --all-groups

# Watch events arrive while you book in the website. Stop with Ctrl+C.
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic appointment.events --formatter-property print.headers=true

# The same, with all older events
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic appointment.events --from-beginning --formatter-property print.headers=true
```

Topics: `appointment.events`, `patient.events`, `identity.events`, `billing.events`, `demo.events`, `patient.import`.

## Database

```bash
docker compose exec postgres psql -U postgres -c '\l'              # all databases
docker compose exec postgres psql -U postgres -d billing -c '\dt'  # tables of one
docker compose exec postgres psql -U postgres -d billing           # type SQL yourself, leave with \q
```

Some things worth seeing:

```bash
# Appointments by status
docker compose exec postgres psql -U postgres -d scheduling \
  -c "SELECT status, count(*) FROM scheduling.appointments GROUP BY status"

# Events that wait for Kafka. Empty when all is well.
docker compose exec postgres psql -U postgres -d scheduling \
  -c "SELECT id, topic, event_type, created_at FROM outbox_events ORDER BY id LIMIT 20"

# The newest alerts and invoices
docker compose exec postgres psql -U postgres -d notification \
  -c "SELECT text, created_at FROM notifications ORDER BY created_at DESC LIMIT 10"
docker compose exec postgres psql -U postgres -d billing \
  -c "SELECT number, status, total FROM invoices ORDER BY created_at DESC LIMIT 10"

# Logins and roles
docker compose exec postgres psql -U postgres -d identity \
  -c "SELECT name, role, active FROM identity.users"

# Which database changes have run?
docker compose exec postgres psql -U postgres -d scheduling \
  -c "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank"
```

Prove that a service cannot open another's database. This must fail with "permission denied":

```bash
docker compose exec postgres psql -U billing -d patient -c "SELECT 1"
```

## Monitoring

The dashboard shows most of this. These ask Prometheus directly:

```bash
# 1 = answers, 0 = down
docker compose exec prometheus promtool query instant http://localhost:9090 'up'

# Alerts that are noticed (pending) or reported (firing)
docker compose exec prometheus promtool query instant http://localhost:9090 'ALERTS'

# Events waiting in each service
docker compose exec prometheus promtool query instant http://localhost:9090 'outbox_waiting_events'

# What Alertmanager is reporting right now
docker compose exec alertmanager amtool alert query --alertmanager.url=http://localhost:9093
```

Check the alert rules and run their tests after a change, in the `deploy` folder:

```bash
docker run --rm -v "$PWD/monitoring:/rules:ro" -w /rules --entrypoint promtool \
  prom/prometheus:v3.13.7 test rules alerts-test.yml
```

## Break something on purpose

**A service goes down.** Booking still works, and an alert fires after about 2 minutes.

```bash
docker compose stop notification
# Book an appointment in the website, watch the dashboard
docker compose start notification        # the doctor's alert arrives now
```

**Kafka goes down.** Booking still works, and the events wait in the outbox.

```bash
docker compose stop kafka
# Book an appointment, then look at the waiting event:
docker compose exec postgres psql -U postgres -d scheduling \
  -c "SELECT event_type, created_at FROM outbox_events"
docker compose start kafka               # the table empties by itself
```

**Billing goes down while a doctor finishes a visit.** The invoice appears later.

```bash
docker compose stop billing
# Complete a visit as the doctor
docker compose start billing
```

## Backups

```bash
docker compose exec backup sh /scripts/backup.sh now     # make one now
docker compose exec backup ls /backups                   # list them
```

Restoring **replaces all data** saved since that backup. The time is the end of the backup's name:

```bash
./restore.sh 2026-12-28_181500
```

## Tests

The backend tests need the database from `docker compose up -d` in the project folder.

**PowerShell, in the project folder:**

```powershell
cd backend
.\mvnw.cmd verify                                        # all backend tests
.\mvnw.cmd -pl billing-service -am verify                # one service
```

```powershell
cd frontend\smart-clinic-ui
npm.cmd run lint
npm.cmd test
npx.cmd playwright install chromium                      # only the first time
npm.cmd run test:e2e                                     # the full run in a browser
```

The browser run needs Kafka too, and built services (`.\mvnw.cmd -DskipTests package`).

**Load test**, in the project folder, while the app is running. The numbers are people at once and seconds:

```powershell
node load-test/booking.mjs 10 10
```

## Git

**PowerShell, in the project folder.** Avoid Git inside WSL on a Windows folder, because it can report changes that are none.

```powershell
git checkout dev
git pull
git log --oneline -10
git tag                                                  # all versions
git checkout v1.0-monolith                               # look at the app before the split
git checkout dev                                         # and back
```

## When something goes wrong

| What you see | What to do |
| --- | --- |
| `Cannot connect to the Docker daemon` | `sudo service docker start` in WSL |
| Port 8080 is already in use | Stop the other way of running it, see [above](#which-way-to-run-it) |
| `password authentication failed for user "postgres"` with `run-local` | A PostgreSQL installed on Windows uses port 5432. In PowerShell as administrator: `Stop-Service postgresql*` |
| `npm.ps1 cannot be loaded` | Use `npm.cmd` |
| A service is "unhealthy" right after the start | Wait 2 minutes and look again with `docker compose ps`. If it stays, read its log |
| Containers stop, or everything is very slow | Not enough memory. Look at `free -h` and `docker stats --no-stream`, and close other programs |
| Everything stopped by itself | WSL shuts down when its last window closes. Keep one open |

**Give WSL more memory:** in `C:\Users\<you>\.wslconfig`, for a computer with 8 GB:

```ini
[wsl2]
memory=5GB
swap=6GB
```

Then run `wsl --shutdown` in PowerShell and open WSL again.

**Free disk space:**

```bash
docker system prune                      # removes stopped containers and leftover images, not the data
```

**Start from zero.** This deletes all data and backups of the setup with monitoring, and cannot be undone. In the `deploy` folder:

```bash
docker compose down --volumes
rm .env                                  # the next start creates new passwords
```
