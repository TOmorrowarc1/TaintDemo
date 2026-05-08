# taint.example.api

描述：用户-facing 的配置与运行接口。该包暴露简洁的构建/运行契约，屏蔽 SootUp 细节。

公共接口概览：

- `TaintConfiguration`
  - `List<Source> sources()` — 返回已注册的 source 列表
  - `List<Sink> sinks()` — 返回已注册的 sink 列表

- `TaintAnalysis extends TaintConfiguration`
  - `AnalysisResult run()` — 执行分析并返回结果

- `Source`（抽象）
  - `SourceKind kind()` — 来源类型（PARAMETER/RETURN_VALUE/TYPE）
  - `String className()` — 目标类全名
  - `String methodName()` — 方法名或签名片段
  - `int parameterIndex()` — 参数索引（默认 -1）
  - `String typeName()` — 当 `kind==TYPE` 时使用

- `Sink`（抽象）
  - `SinkKind kind()` — 汇点类型（PARAMETER/RETURN_VALUE）
  - `String className()`
  - `String methodName()`
  - `int parameterIndex()` — 参数索引（默认 -1）

- `AnalysisResult`
  - `boolean hasFlows()` — 是否存在源到汇的流
  - `List<TaintFlow> flows()` — 检出的流列表
  - `int flowCount()` — 默认实现返回 `flows().size()`

- `TaintFlow`
  - `Source source()`
  - `Sink sink()`
  - `List<String> trace()` — 简单文本化的路径/语句追踪

示例用法（伪代码）：

TaintAnalysis cfg = TaintAnalysis.builder()
  .addSource(...)
  .addSink(...)
  .build();

AnalysisResult r = cfg.run();

设计要点：
- 保持接口不可侵入，允许未来替换底层实现（SootUp 或其他 IR）。
- `Source`/`Sink` 保持仅包含声明性数据，逻辑由分析层实现。