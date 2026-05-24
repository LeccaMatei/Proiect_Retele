# Proiect Retele - Culegerea de informatii sistem la distanta

## Date academice

ASE - Academia de Studii Economice din Bucuresti  
Facultatea de Cibernetica, Statistica si Informatica Economica (CSIE)  
Seria D, Grupa 1090

## 1. Obiectivul proiectului

Proiectul implementeaza o aplicatie distribuita de tip client-server pentru culegerea de informatii sistem la distanta. Comunicatia se realizeaza prin TCP Sockets, iar schimbul de date se face exclusiv cu serializare Java nativa, prin `ObjectInputStream` si `ObjectOutputStream`.

Aplicatia are trei componente principale:

- un protocol comun reprezentat de clasa serializabila `Message`;
- un server concurent care gestioneaza clientii activi si agregarea rezultatelor;
- un client care are rol dublu: operator de consola si tinta pentru executia comenzilor permise.

## 2. Tehnologii utilizate

- Java 17
- TCP Sockets
- `ServerSocket` si `Socket`
- `ObjectInputStream` / `ObjectOutputStream`
- `ExecutorService`
- `ConcurrentHashMap`
- Docker si Docker Compose pentru rularea serverului

Nu sunt folosite biblioteci externe pentru serializare, JSON, Gson sau baze de date.

## 3. Structura pachetelor

```text
src/main/java
└── ro/ase/csie
    ├── common
    │   └── Message.java
    ├── server
    │   ├── Server.java
    │   └── ClientHandler.java
    └── client
        ├── Client.java
        ├── ServerListener.java
        └── SystemCommandExecutor.java
```

### 3.1 Pachetul `ro.ase.csie.common`

Contine clasa `Message`, folosita ca obiect de protocol intre client si server. Clasa implementeaza `Serializable` si contine enum-ul `Type`:

- `REGISTER`
- `UPDATE_LIST`
- `QUERY_REQUEST`
- `QUERY_EXECUTE`
- `QUERY_RESPONSE`
- `FINAL_RESPONSE`
- `DISCONNECT`

Campurile principale sunt:

- `type` - tipul mesajului;
- `senderName` - numele emitatorului;
- `senderIp` - IP-ul emitatorului;
- `payload` - comanda sau continutul textual;
- `targets` - lista clientilor tinta;
- `aggregatedResults` - rezultatele agregate de server.

### 3.2 Pachetul `ro.ase.csie.server`

Serverul ruleaza pe portul `8500` si foloseste `ServerSocket` pentru acceptarea conexiunilor. Pentru fiecare client acceptat se creeaza un `ClientHandler`, rulat intr-un `ExecutorService`.

Clientii activi sunt memorati intr-un:

```java
ConcurrentHashMap<String, ClientHandler>
```

Cheia este numele clientului, iar valoarea este handler-ul asociat conexiunii TCP.

### 3.3 Pachetul `ro.ase.csie.client`

Clientul are doua responsabilitati:

- primeste comenzi de la server si le executa daca sunt permise;
- ofera un meniu de operator pentru trimiterea comenzilor catre toti sau anumiti clienti.

Ascultarea mesajelor serverului se face pe un fir separat, prin clasa `ServerListener`.

## 4. Fluxul de comunicatie

### 4.1 Conectarea unui client

1. Clientul porneste si cere utilizatorului un nume.
2. Clientul detecteaza automat adresa IPv4 locala, daca exista.
3. Clientul trimite catre server un mesaj `REGISTER`.
4. Serverul adauga clientul in `ConcurrentHashMap`.
5. Serverul trimite automat catre toti clientii un mesaj `UPDATE_LIST`.

### 4.2 Deconectarea unui client

1. Operatorul alege optiunea de deconectare.
2. Clientul trimite mesaj `DISCONNECT`.
3. Serverul elimina clientul din lista activa.
4. Serverul face broadcast cu noua lista prin `UPDATE_LIST`.

### 4.3 Interogarea clientilor

1. Operatorul introduce una dintre comenzile permise: `get-cpu` sau `get-disk`.
2. Clientul operator trimite serverului un mesaj `QUERY_REQUEST`.
3. Serverul normalizeaza lista de tinte. Daca lista este goala, serverul selecteaza toti clientii activi.
4. Serverul interogheaza secvential fiecare client tinta prin `QUERY_EXECUTE`.
5. Clientul tinta executa local comanda prin `ProcessBuilder`.
6. Clientul tinta raspunde cu `QUERY_RESPONSE`.
7. Serverul agrega raspunsurile si trimite operatorului un mesaj `FINAL_RESPONSE`.

## 5. Tratarea concurentei

Serverul foloseste doua pool-uri:

- `clientPool` pentru handler-ele conexiunilor TCP;
- `queryPool` pentru procesarea cererilor de interogare.

Separarea este importanta deoarece o cerere de interogare poate astepta raspunsuri de la mai multi clienti. Daca aceasta asteptare s-ar face direct pe thread-ul care citeste socket-ul operatorului, anumite scenarii, cum ar fi interogarea propriului client, ar putea produce blocaje.

Fiecare `ClientHandler` citeste constant mesajele primite de la clientul asociat. Raspunsurile de tip `QUERY_RESPONSE` sunt puse intr-o coada interna `LinkedBlockingQueue`.

Trimiterea obiectelor prin `ObjectOutputStream` este sincronizata pentru a preveni scrierea simultana pe acelasi stream din thread-uri diferite.

## 6. Timeout si error handling

Pentru fiecare client tinta, serverul asteapta maximum 5 secunde un raspuns. Timeout-ul este implementat cu:

```java
pendingResponses.poll(timeout, unit)
```

Daca un client nu raspunde, se deconecteaza sau produce o eroare, serverul nu blocheaza intreaga aplicatie. In schimb, eroarea este introdusa in harta `aggregatedResults`, iar serverul continua cu urmatorul client tinta.

Exemple de mesaje agregate:

- `EROARE: timeout dupa 5 secunde.`
- `EROARE: client indisponibil sau deconectat.`
- `EROARE: comanda nu poate fi executata pe acest sistem.`

## 7. Simularea WMI

Aplicatia simuleaza colectarea de informatii sistem prin doua comenzi controlate:

| Comanda operator | Comanda sistem executata | Scop |
|---|---|---|
| `get-cpu` | `uptime` | Informatii despre incarcare si timp de functionare |
| `get-disk` | `df -h` | Informatii despre spatiul pe disc |

Orice alta comanda este respinsa. Aceasta restrictie reduce riscul executarii arbitrare de comenzi pe masina client.

## 8. Build si rulare locala

### 8.1 Compilare

```bash
mvn clean package
```

Rezultatul este fisierul:

```text
target/proiect-retele-1.0.0.jar
```

### 8.2 Pornirea serverului

```bash
java -cp target/proiect-retele-1.0.0.jar ro.ase.csie.server.Server
```

Serverul asculta pe portul:

```text
8500
```

### 8.3 Pornirea unui client

```bash
java -cp target/proiect-retele-1.0.0.jar ro.ase.csie.client.Client localhost 8500
```

Pentru testare, se pornesc mai multe terminale client si se introduc nume diferite, de exemplu:

- `client1`
- `client2`
- `client3`

## 9. Meniul clientului

Clientul afiseaza urmatorul meniu:

```text
1. Vezi lista de clienti
2. Trimite o comanda catre toti clientii
3. Trimite o comanda catre anumiti clienti
4. Deconectare
```

La optiunea 2, serverul trimite comanda catre toti clientii activi.  
La optiunea 3, operatorul introduce numele clientilor separati prin virgula.

Exemplu:

```text
client1,client3
```

## 10. Dockerizare

### 10.1 Dockerfile

Serverul este containerizat folosind imaginea:

```text
openjdk:17-jdk-slim
```

Portul expus este:

```text
8500
```

### 10.2 Docker Compose

Fisierul `docker-compose.yml` porneste serverul intr-o retea custom izolata:

```text
ase-csie-net
```

### 10.3 Rulare cu Docker Compose

Mai intai se compileaza proiectul:

```bash
mvn clean package
```

Apoi se porneste serverul:

```bash
docker compose up --build
```

Clientii se pot conecta de pe masina gazda la:

```text
localhost:8500
```

## 11. Scenarii de test

### 11.1 Test conectare 3 clienti

1. Porniti serverul.
2. Porniti trei clienti in terminale separate.
3. Introduceti numele `client1`, `client2`, `client3`.
4. Verificati in fiecare client mesajul de actualizare a listei.
5. Alegeti optiunea 1 in oricare client.

Rezultat asteptat:

```text
client1
client2
client3
```

### 11.2 Test comanda catre toti clientii

1. In `client1`, alegeti optiunea 2.
2. Introduceti comanda `get-disk`.
3. Asteptati raspunsul final.

Rezultat asteptat:

- serverul interogheaza toti clientii activi;
- `client1` primeste un `FINAL_RESPONSE`;
- raspunsul contine cate o sectiune pentru fiecare client.

### 11.3 Test comanda catre clienti selectati

1. In `client1`, alegeti optiunea 3.
2. Introduceti comanda `get-cpu`.
3. Introduceti tintele:

```text
client2,client3
```

Rezultat asteptat:

- doar `client2` si `client3` executa interogarea;
- `client1` primeste raspuns agregat doar pentru tintele selectate.

### 11.4 Test comanda invalida

1. Alegeti optiunea 2 sau 3.
2. Introduceti o comanda diferita de `get-cpu` sau `get-disk`.

Rezultat asteptat:

```text
Comanda nepermisa. Sunt acceptate doar get-cpu si get-disk.
```

### 11.5 Test error handling pentru client indisponibil

1. Porniti serverul si trei clienti.
2. Din `client1`, pregatiti o cerere catre `client2,client3`.
3. Inchideti brusc terminalul unuia dintre clientii tinta sau introduceti manual o tinta inexistenta.
4. Trimiteti comanda.

Rezultat asteptat:

- serverul nu se opreste;
- raspunsul final include rezultatul clientului disponibil;
- pentru clientul indisponibil apare mesaj de eroare in rezultatele agregate.

### 11.6 Test timeout

Timeout-ul serverului este de 5 secunde per client. Pentru testare, se poate opri fortat un client in timpul procesarii sau se poate simula un client care nu mai raspunde.

Rezultat asteptat:

```text
EROARE: timeout dupa 5 secunde.
```

Serverul continua procesarea urmatoarelor tinte si trimite raspunsul final operatorului.

## 12. Concluzii

Aplicatia demonstreaza o arhitectura distribuita simpla, dar completa, bazata pe TCP Sockets. Serverul gestioneaza concurent mai multi clienti, mentine lista clientilor activi, distribuie comenzi si agrega raspunsurile. Clientul are rol dublu, putand actiona atat ca operator, cat si ca tinta pentru interogari.

Prin folosirea timeout-urilor, a colectiilor concurente si a sincronizarii pe stream-urile de iesire, aplicatia evita blocajele majore si trateaza controlat erorile de comunicatie.
