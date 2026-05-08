package taint.example.sootup;

import java.util.Optional;

public interface BinaryMethodModel {
    Ids.MethodId methodId();

    Ids.ClassId ownerClassId();

    String ownerClassName();

    String methodName();

    String subSignature();

    boolean hasBody();

    Optional<BinaryBodyModel> body();
}
