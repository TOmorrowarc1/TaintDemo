package taint.example.sootup;

import java.util.concurrent.atomic.AtomicLong;

public final class Ids {
    private Ids() {
    }

    public record ClassId(long value) {
    }

    public record MethodId(long value) {
    }

    public record StmtId(long value) {
    }

    public record ValueId(long value) {
    }

    private static final class Counter {
        private final AtomicLong next = new AtomicLong(1L);

        long nextValue() {
            return next.getAndIncrement();
        }
    }

    public static final class ClassIdAllocator {
        private final Counter counter = new Counter();

        public ClassId nextId() {
            return new ClassId(counter.nextValue());
        }
    }

    public static final class MethodIdAllocator {
        private final Counter counter = new Counter();

        public MethodId nextId() {
            return new MethodId(counter.nextValue());
        }
    }

    public static final class StmtIdAllocator {
        private final Counter counter = new Counter();

        public StmtId nextId() {
            return new StmtId(counter.nextValue());
        }
    }

    public static final class ValueIdAllocator {
        private final Counter counter = new Counter();

        public ValueId nextId() {
            return new ValueId(counter.nextValue());
        }
    }
}