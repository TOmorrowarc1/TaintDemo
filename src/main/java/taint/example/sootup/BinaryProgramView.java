package taint.example.sootup;

import java.util.List;
import java.util.Optional;

public interface BinaryProgramView {
    String inputLocation();

    List<BinaryClassModel> classes();

    Optional<BinaryClassModel> findClass(String className);

    Optional<BinaryMethodModel> findMethod(Ids.MethodId methodId);
}
