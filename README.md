# Campus Shuttle Dispatch

Final group project for CSSD2101 (Object-Oriented Programming), Fall 2026, York University.

This is a command-line Java program that helps a dispatcher decide which shuttle bus drives which trip.
You add buses and trips, then give each trip a bus. If the choice breaks a rule (the bus is too small, in the
wrong place, already busy, or due for servicing), the program says no and lists every reason. All the data
in it is made up.

## How to run it

You need JDK 21 or newer and Maven. We built it on JDK 26.

In IntelliJ: open the project folder and let it load pom.xml. To run the program, run Main (you can give it a
file name as the program argument if you want the data saved between runs). To run the tests, use the Maven
panel: Lifecycle, then test.

In a terminal, from the project folder:


//run all the tests

mvn test

//run the demo script

mvn -q compile exec:java < data/demo.txt

//use it yourself (nothing is saved)

mvn -q compile exec:java

//use it yourself and save to a file

mvn -q compile exec:java -Dexec.args="mydata.txt"


## Commands

Type help in the program to see these. Lines that start with # are ignored, so you can write comments in a script.

- **vehicle** id seats startStop rule: adds a bus. Example: vehicle V1 20 MARKHAM any(M240,T6)
- **trip** id from to leaves arrives passengers: adds a trip. Example: trip T1 MARKHAM KEELE 08:00 09:00 15
- **assign** trip bus: gives a trip to a bus (checks every rule first)
- **unassign** trip: takes a trip off its bus
- **auto smallest** or **auto least**: gives out every trip it can, using either the smallest bus that fits or the bus that has driven the least
- **ground** bus: the bus broke down, so its trips lose their bus
- **restore** bus: the bus is fixed
- **service** bus: the bus was serviced, so its wear goes back to zero
- **endday**: ends the day by adding today's driving to each bus, moving each bus to where it ended up, and clearing the trips
- **vehicles**, **trips**, **status**, **explain** bus: show the current state
- **quit**: exits

A service rule says when a bus has to be serviced. M240 means 240 minutes of driving, T6 means 6 trips, and
any(M240,T6) means whichever comes first. Don't put spaces inside a rule.

Here's what a refused assignment looks like (from data/demo.txt):


assign T2 V1:
Not allowed. Nothing was changed, because:
  - V1 has 20 seats but T2 expects 30 passengers
  - V1 would be at MARKHAM but T2 leaves from KEELE


## The rules it checks

After any change, every bus has to follow all of these, or the change is refused:

- Status: the bus isn't grounded.
- Seats: the bus has at least as many seats as the trip has passengers.
- Location: a trip starts where the bus is. That's the bus's starting stop, or wherever its last trip ended.
- Time: a bus's trips don't overlap, and there are at least 10 minutes between them (exactly 10 is fine, 9 is not).
- Servicing: the bus's wear stays within its rule after each trip (exactly at the limit is fine).
- References: every assignment points at a trip and a bus that exist.

A refused change never changes anything, in memory or in the saved file. If saving fails, the change isn't applied.
If a saved file is damaged or breaks the rules, the program refuses to start with it instead of treating it as empty.

## How it's designed

Everything is in one package, ca.yorku.cssd2101.shuttle.

![UML class diagram](docs/uml-1-overview.png)

The main idea is that DispatchService handles every change in the same four steps: make a new version of the
state, check it, save it, and only then switch to it. Since the state (DispatchState) is immutable, a refused
change can't leave anything half-changed.

- Immutable state and records (DispatchState, Trip, Vehicle): so a refused change leaves everything exactly as it was.
- Strategy (AssignmentPolicy): the two auto-assign options share one interface, and both go through the same validator.
- Composite and Visitor (MaintenanceRule): service rules can be nested, like any(M240,any(T6,M100)), and we need several things
  from them (check a limit, explain the margin, print as text, describe in English). Each of those is its own visitor.
- Repository (DispatchRepository): the service only talks to an interface, so the rules don't know about files, and the tests can
  use fake storage that fails on purpose.
- Results as values (EditResult, Violation): a refusal is a normal result with a list of reasons, not an exception.

If we wanted a new kind of service limit (say, every N days), we'd add one record to MaintenanceRule and one method to each of its
four visitors. The validator, service and repository wouldn't change.

## Tests

There are 46 tests and they all pass. They cover:

- the edges of each rule (exactly at the limit passes, one over fails)
- bad input
- a refused change leaving the state alone
- a failed save
- broken or half-written files
- a random test that does 3,000 actions and checks after every one that the state is still valid

Run them with mvn test. Which requirement each test covers is listed in
[docs/requirements-to-test.md](docs/requirements-to-test.md).

We don't test threads (the program only runs one thing at a time), losing power in the middle of a save, or most of the
command-line parsing.

## Documentation

- Javadoc: open docs/api/index.html in a browser. In IntelliJ you can regenerate it with Tools, then Generate JavaDoc.
- UML diagram: docs/uml-1-overview.png
- Requirements to tests: docs/requirements-to-test.md
- Demo script: data/demo.txt

The saved file is plain text with one record per line: a header line, then V lines for buses, T lines for trips, and A lines for assignments.

## Limitations

- Auto-assign isn't perfect. It goes through the trips in order of departure and takes the first good choice, so it can leave out a trip that a different earlier choice would have fit.
- One day at a time. Times are minutes from midnight, so a trip can't go past midnight.
- One user at a time. There's no locking if two programs use the same file.
- Saving is all-or-nothing, but not crash-proof. A save replaces the file completely or not at all, but we don't force it onto the disk, so a power cut could still lose it.
- Basic command line. Words are split on spaces, so a rule has to be typed without spaces. Ids can only use letters, digits, underscore and dash, up to 32 characters.
- Slow on huge inputs. Every change re-checks the whole state, which is fine for dozens of trips but not thousands.
