# Bus Booking

A bus seat booking application built with Java 21 and Spring Boot 3.5. Passengers can search trips, hold a seat for a few minutes, book it, cancel it again and list their bookings. It currently consists of the REST API.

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

The interactive API documentation is at http://localhost:8080/swagger-ui.html while the application runs. Websites that may call the API from a browser are listed in `app.cors.allowed-origins`.

The data is kept in an in-memory H2 database and is lost when the application stops.

To start with demo data on Windows:

```powershell
java -jar target\bus-booking-0.0.1-SNAPSHOT.jar "--spring.profiles.active=demo"
```

On macOS and Linux:

```bash
java -jar target/bus-booking-0.0.1-SNAPSHOT.jar "--spring.profiles.active=demo"
```

The demo data contains three buses, four routes between Mangalore, Bengaluru and Mysuru, and six trips for each of the next seven days.

## API

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/health` | Shows whether the application is running |
| POST | `/api/buses` | Creates a bus |
| GET | `/api/buses` | Lists all buses |
| POST | `/api/routes` | Creates a route |
| GET | `/api/routes` | Lists all routes |
| POST | `/api/trips` | Creates a trip with all its seats |
| GET | `/api/trips` | Searches trips by cities and date |
| GET | `/api/trips/{id}/seats` | Shows a trip with all its seats |
| POST | `/api/trips/{id}/seats/{seatNumber}/hold` | Holds a seat for a few minutes |
| DELETE | `/api/trips/{id}/seats/{seatNumber}/hold` | Gives a held seat back early |
| POST | `/api/bookings` | Books a held seat |
| POST | `/api/bookings/{reference}/cancel` | Cancels a booking and frees its seat |
| POST | `/api/bookings/search` | Lists the bookings of a passenger |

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

Example body for creating a trip. All times are local Indian times without a time zone, and values with a time zone, such as a `Z` at the end, are rejected:

```json
{
  "busId": 1,
  "routeId": 1,
  "departureTime": "2030-01-15T21:00",
  "arrivalTime": "2030-01-16T05:30",
  "fare": 850
}
```

The departure must be in the future and within one year, so replace the example dates.

Example address for a trip search. It returns the trips that have not left yet, with their number of available seats:

```
http://localhost:8080/api/trips?from=Mangalore&to=Bengaluru&date=2030-01-15
```

Example of a seat map, with the trip shortened to its id and only two of the seats:

```json
{
  "trip": {
    "id": 1
  },
  "seats": [
    {
      "seatNumber": "1A",
      "row": 1,
      "status": "FREE"
    },
    {
      "seatNumber": "1B",
      "row": 1,
      "status": "BOOKED"
    }
  ]
}
```

Example response for holding a seat. The hold ends by itself after `app.hold-duration`, which is 5 minutes by default. The token identifies the hold, so only the client that holds the seat should know it:

```json
{
  "tripId": 1,
  "seatNumber": "1A",
  "holdToken": "3f2b8c1e-5d47-4a9b-8e60-1c7d9f2a4b35",
  "expiresAt": "2030-01-15T09:35:00Z"
}
```

To give the seat back early, send the token in the header `Hold-Token`. A background job clears expired holds once per `app.hold-clean-up-interval`, which is 1 minute by default, although they already count as free.

Example body for booking a held seat, with the token from the hold:

```json
{
  "holdToken": "3f2b8c1e-5d47-4a9b-8e60-1c7d9f2a4b35",
  "passengerName": "Asha Rao",
  "email": "asha@example.com"
}
```

Example response, with the trip shortened to its id. Sending the same request again returns the same booking:

```json
{
  "reference": "K7MPX2RD",
  "status": "CONFIRMED",
  "seatNumber": "1A",
  "trip": {
    "id": 1
  },
  "passengerName": "Asha Rao",
  "email": "asha@example.com",
  "fare": 850.00,
  "createdAt": "2030-01-15T09:32:00Z",
  "cancelledAt": null
}
```

Example body for cancelling a booking. The reference and the email must both match. A booking can be cancelled until the trip leaves, and the seat is free again at once:

```json
{
  "email": "asha@example.com"
}
```

Example body for listing bookings. The email and one of its booking references are needed, because there is no login:

```json
{
  "reference": "K7MPX2RD",
  "email": "asha@example.com"
}
```

The newest bookings come first. `?page` selects the page, starting at 0, and `?size` sets the number of bookings per page, which is 10 by default and at most 50. Example response, with the booking shortened:

```json
{
  "content": [
    {
      "reference": "K7MPX2RD",
      "status": "CONFIRMED",
      "seatNumber": "1A"
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1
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

## How double booking is prevented

Every seat of a trip is one row in the database. Holding a seat locks that row with `select ... for update`, so a second request for the same seat waits until the first one has finished and then gets a 409. Other seats are not blocked. A request waits at most 3 seconds for the lock.

Confirming a booking locks the same row. The hold token stops working once the seat is booked, and each token can lead to only one booking. So a double click or a lost answer never books twice. Cancelling locks the booking, so a repeated cancellation never frees a seat that someone else has booked since.

`SeatHoldConcurrencyTest` shows the result without and with the lock.

## Development

Built with Claude Code as an AI coding assistant. Every change was tested before it was committed.
