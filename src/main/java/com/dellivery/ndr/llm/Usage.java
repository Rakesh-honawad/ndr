package com.dellivery.ndr.llm;

/** Tokens the model reported for the message being handled on this thread. */
public final class Usage {
    private static final ThreadLocal<int[]> TOKENS = ThreadLocal.withInitial(() -> new int[3]);
    private Usage() {}

    static void add(int input, int output) {
        int[] t = TOKENS.get();
        t[0] += input;
        t[1] += output;
        t[2]++;
    }

    /** {input, output, calls}, then reset. */
    public static int[] take() {
        int[] t = TOKENS.get();
        TOKENS.remove();
        return t;
    }
}
