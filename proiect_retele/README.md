# Proiect Retele - Culegerea de informatii sistem la distanta

ASE - Facultatea de Cibernetica (CSIE)  
Seria D, Grupa 1090

Aplicatie academica distribuita de tip client-server, implementata in Java 17 cu TCP Sockets, `ObjectInputStream` si `ObjectOutputStream`.

## Structura

- `ro.ase.csie.common` - protocolul comun, clasa `Message`
- `ro.ase.csie.server` - serverul concurent si handler-ele clientilor
- `ro.ase.csie.client` - clientul cu rol dublu: tinta si operator

## Build

```bash
mvn clean package
```

## Rulare locala

Terminal server:

```bash
java -cp target/proiect-retele-1.0.0.jar ro.ase.csie.server.Server
```

Terminal client:

```bash
java -cp target/proiect-retele-1.0.0.jar ro.ase.csie.client.Client localhost 8500
```

Porniti mai multe terminale client pentru testarea comunicatiei distribuite.

## Rulare Docker pentru server

```bash
mvn clean package
docker compose up --build
```

Clientii pot rula local si se pot conecta la `localhost:8500`.

## Comenzi acceptate

- `get-cpu` - ruleaza `uptime`
- `get-disk` - ruleaza `df -h`

Orice alta comanda este respinsa la nivel de client.

Pentru documentatia completa de predare, consultati `DOCUMENTATIE.md`.
