# Final UML diagrams

These diagrams are **reverse-engineered from the final code** with a deterministic tool, the last step of the
course process ("Generate a UML class diagram from the implementation using a deterministic tool"). They are
written in PlantUML, as in the course's Account Manager example. Each diagram has its `.puml` source and the
rendered `.svg` and `.png`. The earlier design-time files in `docs/uml/` are kept as history.

## Class diagrams

| File | Contents |
|---|---|
| `class-diagram-full` | Every class, abstract class, interface, enumeration, record and exception in all packages, with attributes, constructors, operations (including `main`) and the exceptions each operation `throws`. Zoom in on the SVG. |
| `class-diagram-mvc` | The MVC architecture: `Model`, `View`, `Controller`, `ModelListener`, `ModelEvent`, `AbstractModel`, `AbstractController`, `JFrameView` and the classes that implement them. |
| `class-diagram-model` | The model packages: domain classes, services, exceptions and persistence. |
| `class-diagram-view-controller` | The view and controller packages. |

Notation: hollow triangle, solid line = generalization (extends); hollow triangle, dashed line = realization (implements);
open arrow = navigable association named after the attribute (one arrow per pair of classes, listing every attribute that holds the other class), with multiplicity `1` or `*`; circled plus = nested class.
`+` public, `#` protected, `-` private, `~` package; underlined = static; italic = abstract.
Members the Java compiler adds by itself (enum constructors, `values`/`valueOf`, and record `equals`/`hashCode`/`toString` not written in the code) are not shown.

## Statecharts

| File | Contents |
|---|---|
| `statechart-reservation` | Reservation lifecycle (`ReservationStatus`): reserve → Active → Checked out → Completed, or Cancelled / Expired, with the guards enforced by the code. |
| `statechart-equipment` | Equipment states: Operational, Checked out, Non-operational, and maintenance. |
| `statechart-maintenance` | MaintenanceRecord states: Open and Closed, with the opening rules (FR-31 to FR-34). |
| `statechart-screens` | The user interface: every window and pop-up dialog and the events that move between them. |

## Regenerating

Requires Java 17 and PlantUML (`brew install plantuml`). The class diagrams are generated from the compiled code;
the statecharts are written by hand, so edit `statechart-*.puml` directly. From the project root:

```bash
./gradlew compileJava
cd docs/uml/final
python3 tools/reverse.py ../../../build/classes/java/main   # reads the classes with javap, writes model.json
python3 tools/puml.py                                       # writes class-diagram-*.puml
rm model.json                                               # temporary file, do not commit
plantuml -tsvg *.puml
PLANTUML_LIMIT_SIZE=16384 plantuml -tpng *.puml             # the full diagram is wider than the default PNG limit
```
