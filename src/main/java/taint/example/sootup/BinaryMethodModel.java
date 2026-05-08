package taint.example.sootup;

import java.util.Optional;

public interface BinaryMethodModel {
    String methodName();

    String subSignature();

    Optional<BinaryBodyModel> body();
}
