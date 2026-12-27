package com.auth.thekami.fileio;

interface IEnteKdf {
    boolean derive(in byte[] password, in byte[] salt, long memory, long operations, out byte[] key);
}
