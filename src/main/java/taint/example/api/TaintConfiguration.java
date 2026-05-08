package taint.example.api;

import java.util.List;

public interface TaintConfiguration {
    List<Source> sources();

    List<Sink> sinks();
}
