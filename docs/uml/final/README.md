# Final UML diagrams

These diagrams are **reverse-engineered from the final code**, the last step of the course process
("Reverse engineer the code to produce a consistent UML class diagram"). The earlier design-time
files in `docs/uml/` (`class-diagram-initial.puml`, `class-diagram-admin.puml`, …) are kept as history.

## Class diagrams

| File | Contents |
|---|---|
| `class-diagram-full` (.svg / .pdf) | Every class, abstract class, interface, enumeration, record and exception in all packages, with attributes, constructors, operations (including `main`) and the exceptions each operation `throws`. Zoom in on the SVG or PDF. |
| `class-diagram-mvc` | The MVC architecture: `Model`, `View`, `Controller`, `ModelListener`, `ModelEvent`, `AbstractModel`, `AbstractController`, `JFrameView` and the classes that implement them. |
| `class-diagram-model` | The model packages: domain classes, services, exceptions and persistence. |
| `class-diagram-view-controller` | The view and controller packages. |

Notation: hollow-triangle solid line = generalization (extends); hollow-triangle dashed line = realization (implements);
open arrow = navigable association named after the attribute, with multiplicity `1` or `*`; dotted line with a circle = nested class.
`+` public, `#` protected, `-` private, `~` package; underlined = static; italic = abstract.

## Statecharts

| File | Contents |
|---|---|
| `statechart-reservation` | Reservation lifecycle (`ReservationStatus`): reserve → Active → Checked out → Completed, or Cancelled / Expired, with the guards enforced by the code. |
| `statechart-equipment` | Equipment states: Operational, Checked out, Non-operational, and maintenance. |
| `statechart-maintenance` | MaintenanceRecord states: Open and Closed, with the opening rules (FR-31 to FR-34). |
| `statechart-screens` | The user interface: every window and pop-up dialog and the events that move between them. |

## Regenerating

Requires Java 17 and Graphviz (`dot`). From the project root:

```bash
./gradlew compileJava
cd docs/uml/final
python3 tools/reverse.py ../../../build/classes/java/main   # reads the classes with javap, writes model.json
python3 tools/draw.py                                       # class diagrams
python3 tools/states.py                                     # statecharts
python3 tools/puml.py                                       # PlantUML versions in plantuml/
plantuml -tsvg plantuml/*.puml                              # needs PlantUML installed
```

The `plantuml/` folder holds the same diagrams in PlantUML form, generated from the same model and the same rules.
