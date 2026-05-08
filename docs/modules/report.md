# taint.example.report

描述：结果展示与示例演示的输出契约。该包不包含分析逻辑，仅负责格式化与展示 `AnalysisResult`。

接口：

- `ResultPrinter`
  - `void print(AnalysisResult result)` — 将分析结果以人类可读形式输出（控制台或日志）

建议实现：
- `ConsoleResultPrinter`：在控制台打印摘要与每条 `TaintFlow` 的 trace
- `JsonResultPrinter`：将 `AnalysisResult` 序列化为 JSON（便于机器处理或集成测试）

注意：打印器应只读取 `AnalysisResult` 的抽象接口，不应访问底层 IR。