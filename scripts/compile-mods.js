const { spawnSync } = require("node:child_process");
const { readdirSync, statSync } = require("node:fs");
const path = require("node:path");

const root = path.resolve(__dirname, "..");
const wrapper = process.platform === "win32" ? "gradlew.bat" : "gradlew";
const compileCommand = `${path.join("..", wrapper)} compileJava`;
const successful = [];
const failed = [];

const directories = readdirSync(root, { withFileTypes: true })
	.filter(entry => entry.isDirectory())
	.map(entry => entry.name)
	.sort();

for (const name of directories) {
	const cwd = path.join(root, name);
	const settings = statSync(path.join(cwd, "settings.gradle"), { throwIfNoEntry: false });
	if (!settings?.isFile()) {
		continue;
	}

	console.log(`\nCompiling ${name}...`);
	const result = spawnSync(compileCommand, { cwd, shell: true, stdio: "inherit" });
	if (result.error) {
		console.error(result.error.message);
	}
	if (result.status === 0) {
		successful.push(name);
	} else {
		failed.push(name);
	}
}

for (const [label, names] of [["Successful", successful], ["Failed", failed]]) {
	console.log(`\n${label} (${names.length})`);
	for (const name of names) {
		console.log(`  ${name}`);
	}
}

process.exitCode = failed.length > 0 ? 1 : 0;
