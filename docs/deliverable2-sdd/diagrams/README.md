# SDD diagrams

PlantUML sources of every figure in the Software Design Document. Each `.puml` file has a `.png` with the same name, identical to the image used in the document. All diagrams share the style in `skin.iuml`.

These files are separate from `docs/diagrams`, which belongs to the RAD.

| Figure | Source | Content |
| --- | --- | --- |
| 1 | `subsystems.puml` | Subsystem decomposition |
| 2 | `services.puml` | Service classes and interfaces of the subsystems |
| 3 | `cls_presentation.puml` | Class diagram: cli and gui |
| 4 | `cls_control.puml` | Class diagram: control |
| 5 | `cls_reading.puml` | Class diagram: input (reading, tokenizing, parsing) |
| 6 | `cls_chain.puml` | Class diagram: input (Chain of Responsibility) |
| 7 | `cls_llm.puml` | Class diagram: llm |
| 8 | `cls_adapter.puml` | Class diagram: generation (Adapter, Composite) |
| 9 | `cls_builder.puml` | Class diagram: generation (Strategy, Builder) |
| 10 | `cls_output.puml` | Class diagram: output |
| 11 | `cls_model.puml` | Class diagram: model |
| 12 | `deployment.puml` | Deployment diagram |
| 13 | `seq_validate.puml` | Sequence diagram: loading, validation, normalization |
| 14 | `seq_generate.puml` | Sequence diagram: scenario generation |
| 15 | `seq_export.puml` | Sequence diagram: export with safe file writing |
| 16 | `seq_gui.puml` | Sequence diagram: threads of the graphical interface |
| 17 | `boundary.puml` | State diagram: life cycle of a command-line run |

To regenerate the images (PlantUML and Graphviz installed):

```bash
cd docs/deliverable2-sdd/diagrams
plantuml -tpng *.puml
```
