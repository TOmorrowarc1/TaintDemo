# taint.example.analysis

描述：分析引擎契约，负责将 `TaintConfiguration` 与 `BinaryProgramView` 结合，执行标量 taint 传播并返回 `AnalysisResult`。

接口：

- `FlowAnalyzer`
  - `AnalysisResult analyze(TaintConfiguration configuration, BinaryProgramView programView)`
    - `configuration`：包含用户声明的 sources/sinks
    - `programView`：后端二进制模型
    - 返回值：包含所有发现的 `TaintFlow`

建议实现要点：
- 使用 CFG 固定点迭代来实现传播（满足 `Taint.md` 中的规则）。
- 提供可配置的传播策略（可选）：例如是否跨库调用、如何处理外部方法等。
- 提供调试钩子以输出中间 taint 集合或局部路径。

快速实现路线（建议）：
1. 实现一个 `SimpleFlowAnalyzer`：对每个方法遍历语句，基于文本化 `statements()` 做局部传播，并通过方法调用名做跨方法传播（保守处理）。
2. 当稳定后，将 `BinaryBodyModel` 从 `List<String>` 升级为更富的语句/值结构以提高精度。