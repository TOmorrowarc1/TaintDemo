package taint.example.api;

import java.util.Objects;
import taint.example.sootup.Ids;

public final class DataValue {
    private final Ids.ValueId id;
    private final String className;
    private final String methodName;
    private final int parameterIndex;

    public DataValue(String className, String methodName, int parameterIndex) {
        this(null, className, methodName, parameterIndex);
    }

    public DataValue(Ids.ValueId id, String className, String methodName, int parameterIndex) {
        this.id = id;
        this.className = Objects.requireNonNull(className, "className");
        this.methodName = Objects.requireNonNull(methodName, "methodName");
        this.parameterIndex = parameterIndex;
    }

    public Ids.ValueId id() {
        return id;
    }

    public boolean hasId() {
        return id != null;
    }

    public String className() {
        return className;
    }

    public String methodName() {
        return methodName;
    }

    public int parameterIndex() {
        return parameterIndex;
    }

    public DataValue withId(Ids.ValueId newId) {
        return new DataValue(newId, className, methodName, parameterIndex);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DataValue)) {
            return false;
        }
        DataValue other = (DataValue) o;
        return Objects.equals(id, other.id)
                && parameterIndex == other.parameterIndex
                && className.equals(other.className)
                && methodName.equals(other.methodName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, className, methodName, parameterIndex);
    }

    @Override
    public String toString() {
        return "DataValue{id=" + id + ", className='" + className + '\''
                + ", methodName='" + methodName + '\''
                + ", parameterIndex=" + parameterIndex + '}';
    }
}