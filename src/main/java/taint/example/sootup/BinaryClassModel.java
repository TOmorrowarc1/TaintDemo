package taint.example.sootup;

import java.util.List;
import java.util.Optional;

public interface BinaryClassModel {
    Ids.ClassId classId();

    String className();

    List<BinaryMethodModel> methods();

    Optional<BinaryMethodModel> findMethod(String subSignature);

    Optional<BinaryMethodModel> findMethod(Ids.MethodId methodId);
}
