# Bus Booking

A bus seat booking application built with Java 21 and Spring Boot 3.5. It is at an early stage: buses and routes can be created and listed through the API, and the tables for trips and seats are in place.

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

## API

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/health` | Shows whether the application is running |
| POST | `/api/buses` | Creates a bus |
| GET | `/api/buses` | Lists all buses |
| POST | `/api/routes` | Creates a route |
| GET | `/api/routes` | Lists all routes |

Example body for creating a bus:

```json
{
  "registrationNumber": "KA19AB1234",
  "name": "Coastal Express",
  "seatRows": 10
}
```

Example body for creating a route:

```json
{
  "origin": "Mangalore",
  "destination": "Bengaluru"
}
```

Every error has the same shape. `fieldErrors` is empty unless single fields are the problem:

```json
{
  "timestamp": "2030-01-15T09:30:00.123456Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Some fields are not valid",
  "path": "/api/buses",
  "fieldErrors": [
    {
      "field": "seatRows",
      "message": "must be less than or equal to 15"
    }
  ]
}
```

## Development

Built with Claude Code as an AI coding assistant. Every change was tested before it was committed.
