package taint.example.samples;

public class Sum {
    // simple method used for SootUp structural tests
    public int add(int a, int b) {
        int c = a + b;
        return c;
    }
}
