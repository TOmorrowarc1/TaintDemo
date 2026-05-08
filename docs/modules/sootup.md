# taint.example.sootup

描述：SootUp 后端的适配器契约。将编译后的二进制/类路径信息以轻量模型暴露给分析层。

接口概览：

- `BinaryProgramView`
  - `String inputLocation()` — 二进制/类路径根
  - `List<BinaryClassModel> classes()`
  - `Optional<BinaryClassModel> findClass(String className)`

- `BinaryClassModel`
  - `String className()`
  - `List<BinaryMethodModel> methods()`
  - `Optional<BinaryMethodModel> findMethod(String subSignature)`

- `BinaryMethodModel`
  - `String methodName()`
  - `String subSignature()` — 如 `int foo(int)`，用于定位方法
  - `Optional<BinaryBodyModel> body()`

- `BinaryBodyModel`
  - `List<String> statements()` — 最简化的文本化语句序列（分析器可自行解析/映射）

设计说明：
- 该包只提供抽象契约，实际实现应封装 SootUp 细节。实现可以直接返回 SootUp 对象或将其映射为更简单的表示。
- `statements()` 为简化接口：分析器可以先用文本化语句做快速原型，随后逐步替换为 richer API（Stmt 对象、Value 对象）。
- 保证实现易替换：未来若想用不同的 IR（非 SootUp），只需提供新的 `BinaryProgramView` 实现。