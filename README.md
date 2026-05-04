# IDE Restarter

A minimal IntelliJ plugin that exposes a localhost HTTP endpoint to trigger IDE restart programmatically.

## How it works

On startup the plugin binds a lightweight HTTP server to a random port on `localhost`.
The port is written to `~/.ide-restarter/port` so scripts and other plugins can discover it.

### Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/ide-restarter/restart` | Triggers IDE restart |
| `GET`  | `/api/ide-restarter/ping` | Health check (returns `ok`) |

### Usage from a script or run configuration

```bash
PORT=$(cat ~/.ide-restarter/port)
curl -X POST "http://localhost:$PORT/api/ide-restarter/restart"
```

### Usage from another plugin (Kotlin)

```kotlin
val port = File(System.getProperty("user.home"), ".ide-restarter/port").readText().trim().toInt()
URL("http://localhost:$port/api/ide-restarter/restart").openConnection().apply {
    (this as HttpURLConnection).requestMethod = "POST"
    responseCode // trigger the request
}
```

## Building

```bash
./gradlew buildPlugin
```

The plugin ZIP will be in `build/distributions/`.

## Deploy to running IDE

```bash
./gradlew deployToMainIde
```

Then restart the IDE (or use the endpoint itself after first install).
