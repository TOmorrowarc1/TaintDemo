package taint.example.api;

import java.util.List;

public interface TaintFlow {
    Source source();

    Sink sink();

    List<String> trace();
}
