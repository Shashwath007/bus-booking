# Bus Booking

A bus seat booking application built with Java 21 and Spring Boot 3.5. It is at an early stage: the application starts, creates its tables for buses, routes, trips and seats, and answers a health check.

## Requirements

JDK 21 with `JAVA_HOME` set. Maven does not need to be installed, because the wrapper downloads it.

## Build

Windows:

```powershell
.\mvnw.cmd clean verify
```

macOS and Linux:

```bash
./mvnw clean verify
```

## Run

Windows:

```powershell
java -jar target\bus-booking-0.0.1-SNAPSHOT.jar
```

macOS and Linux:

```bash
java -jar target/bus-booking-0.0.1-SNAPSHOT.jar
```

The API listens on http://localhost:8080. `GET /api/health` shows whether it is running.

The data is kept in an in-memory H2 database and is lost when the application stops.

## Development

Built with Claude Code as an AI coding assistant. Every change was tested before it was committed.
