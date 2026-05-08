package taint.example.sootup;

import java.util.List;
import java.util.Optional;

public interface BinaryClassModel {
    String className();

    List<BinaryMethodModel> methods();

    Optional<BinaryMethodModel> findMethod(String subSignature);
}
