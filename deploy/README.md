# Going live

The website runs on Cloudflare Pages. The gateway, the services, Kafka and the database run on one small Arm server (Oracle Cloud Always Free). Browsers only see the website address, and a small Cloudflare function forwards `/api` to the server.

Do these steps once, in this order. Never put a password, key or token in the repo or in a chat.

## 1. Server and name

1. In Oracle Cloud, create an **Ubuntu 24.04** instance with the **VM.Standard.A1.Flex** shape. Download its SSH key.
2. In the instance's subnet, open the security list and allow incoming TCP on ports **80** and **443** from `0.0.0.0/0`.
3. At duckdns.org, create a name and set its IP to the server's public IP. Below it is `my-clinic.duckdns.org`.

## 2. Website

In Cloudflare, create a Pages project from this GitHub repo:

| Setting | Value |
| --- | --- |
| Production branch | `main` |
| Root directory | `frontend/smart-clinic-ui` |
| Build command | `npm run build` |
| Output directory | `dist` |
| Variable `API_ORIGIN` | `https://my-clinic.duckdns.org` |

Note the website address, for example `https://my-clinic.pages.dev`.

## 3. Prepare the server

Connect with SSH, then:

```bash
sudo apt update && sudo apt install -y docker.io docker-compose-v2 git
sudo usermod -aG docker ubuntu

# Oracle's Ubuntu also has its own firewall
sudo iptables -I INPUT 1 -p tcp -m multiport --dports 80,443 -j ACCEPT
sudo netfilter-persistent save

git clone https://github.com/Rahulwagadre/smart-clinic-platform.git
smart-clinic-platform/deploy/setup.sh my-clinic.duckdns.org https://my-clinic.pages.dev
```

Log out and in again, so that you can use Docker. `setup.sh` creates `deploy/.env` with new secrets. Keep a private copy somewhere safe.

## 4. Automatic releases

1. On your own computer, make a key that only GitHub uses: `ssh-keygen -t ed25519 -f deploy_key -N ""`. Add the content of `deploy_key.pub` as a line in `~/.ssh/authorized_keys` on the server.
2. In the GitHub repo, open Settings > Secrets and variables > Actions and add:

| Kind | Name | Value |
| --- | --- | --- |
| Secret | `DEPLOY_SSH_KEY` | Content of the file `deploy_key` |
| Secret | `DEPLOY_KNOWN_HOSTS` | Output of `ssh-keyscan my-clinic.duckdns.org` |
| Variable | `DEPLOY_HOST` | `my-clinic.duckdns.org` |

3. Merge `dev` into `main`. When the tests pass, the Release workflow builds the images and updates the server.
4. The first release fails if the server may not download the images. On GitHub, open your profile > Packages. For `smart-clinic-api`, `notification-service` and `gateway`, open Package settings and make the package public. Then run the failed job again.

Open the website and try the demo buttons. Then tag the version: `git tag v1.0-monolith && git push origin v1.0-monolith`.

## Everyday tasks

Run these in `smart-clinic-platform/deploy` on the server.

| Task | Command |
| --- | --- |
| See if everything is healthy | `docker compose ps` |
| Read a log | `docker compose logs --tail 100 api` (or `notification`, `gateway`, `kafka`) |
| Follow one request through all services | `docker compose logs \| grep <request ID>` |
| Go back to an older version | `./update.sh <commit>` |
| Back up now | `docker compose exec backup sh /scripts/backup.sh now` |
| List backups | `docker compose exec backup ls /backups` |

A version that does not become healthy is replaced by the previous one automatically. Database changes are not undone, so read a release's migrations before going back further.

Backups run every night at 23:45 in India and are kept for 7 days. They are on the same server, so they protect against mistakes, not against losing the server.

### Restore a backup

This replaces everything saved since the backup.

```bash
docker compose stop api notification
docker compose exec backup sh -c 'dropdb smart_clinic && createdb smart_clinic && pg_restore --exit-on-error --dbname=smart_clinic /backups/<smart_clinic file>'
docker compose exec backup sh -c 'dropdb notification && createdb notification && pg_restore --exit-on-error --dbname=notification /backups/<notification file>'
docker compose up --detach --wait
```
