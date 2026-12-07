package com.example.wenhanclient.nogravity;

public final class NoGravityConfig {
	public static final NoGravityMode DEFAULT_MODE = NoGravityMode.OFF;

	public NoGravityMode mode = DEFAULT_MODE;

	public NoGravityConfig copy() {
		NoGravityConfig copy = new NoGravityConfig();
		copy.mode = this.mode == null ? DEFAULT_MODE : this.mode;
		return copy;
	}
}
