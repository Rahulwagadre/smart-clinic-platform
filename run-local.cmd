@echo off
rem Builds and starts the whole app on Windows, each part in its own window.
rem Needs JDK 21, Node.js, and the database and Kafka from: docker compose up -d
cd /d "%~dp0backend"
call mvnw.cmd -DskipTests package || exit /b 1

set DEMO_ENABLED=true
start "Smart Clinic identity" cmd /k java -Xmx256m -jar identity-service\target\identity-service-0.0.1-SNAPSHOT.jar
start "Smart Clinic scheduling" cmd /k java -Xmx256m -jar scheduling-service\target\scheduling-service-0.0.1-SNAPSHOT.jar
start "Smart Clinic billing" cmd /k java -Xmx256m -jar billing-service\target\billing-service-0.0.1-SNAPSHOT.jar
start "Smart Clinic patients" cmd /k java -Xmx256m -jar patient-service\target\patient-service-0.0.1-SNAPSHOT.jar
start "Smart Clinic notifications" cmd /k java -Xmx256m -jar notification-service\target\notification-service-0.0.1-SNAPSHOT.jar
start "Smart Clinic gateway" cmd /k java -Xmx256m -jar gateway\target\gateway-0.0.1-SNAPSHOT.jar

cd /d "%~dp0frontend\smart-clinic-ui"
call npm.cmd install || exit /b 1
start "Smart Clinic website" cmd /k npm.cmd run dev
echo.
echo Open http://localhost:5173 when the windows have started. To stop, close these windows.
