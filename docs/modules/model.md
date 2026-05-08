# taint.example.model

描述：分析领域模型与抽象类型系统。此包与 IR 解耦，仅表示分析所需的语义。

导出项：

- `SourceKind`（enum）
  - `PARAMETER`, `RETURN_VALUE`, `TYPE`

- `SinkKind`（enum）
  - `PARAMETER`, `RETURN_VALUE`

- `ProgramTypeKind`（enum）
  - `PRIMITIVE`, `REFERENCE`, `VOID`
  - 用于将 SootUp 的类型映射到分析中更粗粒度的类别

- `TaintState`（enum）
  - `UNTAINTED`, `TAINTED`, `UNKNOWN`, `SANITIZED`
  - 表示分析域中的标签状态

职责与语义：
- 将程序类型（Jimple/bytecode）和分析抽象类型分离。
- 提供稳定的标签/类别集合供分析器使用。
- 支持后续扩展（如 sanitizer、taint kind 层次）。

注意：本包不包含 IR 访问或控制流信息，仅为分析提供元数据。