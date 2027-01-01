import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const scriptDirectory = path.dirname(fileURLToPath(import.meta.url));
const frontendDirectory = path.resolve(scriptDirectory, '..');
const repositoryDirectory = path.resolve(frontendDirectory, '..');
const reportPath = path.join(frontendDirectory, 'coverage', 'lcov.info');

if (!existsSync(reportPath)) {
  throw new Error(`Coverage report was not generated: ${reportPath}`);
}

const report = readFileSync(reportPath, 'utf8');
const normalizedReport = report.replace(/^SF:(.+)$/gm, (_record, sourcePath) => {
  const portablePath = sourcePath.replaceAll('\\', '/');
  const absolutePath = path.isAbsolute(portablePath)
    ? path.resolve(portablePath)
    : path.resolve(frontendDirectory, portablePath);
  const repositoryRelativePath = path.relative(repositoryDirectory, absolutePath);

  if (
    repositoryRelativePath.startsWith(`..${path.sep}`) ||
    path.isAbsolute(repositoryRelativePath) ||
    !repositoryRelativePath.startsWith(`frontend${path.sep}src${path.sep}`) ||
    !existsSync(absolutePath)
  ) {
    throw new Error(`LCOV source does not resolve to a frontend source file: ${sourcePath}`);
  }

  return `SF:${repositoryRelativePath.split(path.sep).join('/')}`;
});

writeFileSync(reportPath, normalizedReport);
console.log(`Normalized ${reportPath} source paths for repository-root SonarCloud analysis.`);
