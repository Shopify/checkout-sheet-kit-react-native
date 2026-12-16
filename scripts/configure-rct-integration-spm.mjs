import crypto from 'node:crypto';
import {readFileSync, writeFileSync} from 'node:fs';
import {join} from 'node:path';
import {fileURLToPath} from 'node:url';
import {parseArgs} from 'node:util';

const HEADER_ONLY_PRODUCTS = [
  'ReactHeaders',
  'ReactNativeHeaders',
  'ReactNativeDependenciesHeaders',
];

function deterministicUuid(seed) {
  return crypto
    .createHash('sha256')
    .update(seed)
    .digest('hex')
    .slice(0, 24)
    .toUpperCase();
}

function quoteIfNeeded(value) {
  return /^[A-Za-z0-9_./]+$/.test(value) ? value : JSON.stringify(value);
}

function unquote(value) {
  const trimmed = value.trim();
  if (trimmed.startsWith('"') && trimmed.endsWith('"')) {
    return trimmed.slice(1, -1).replace(/\\(["\\])/g, '$1');
  }
  return trimmed;
}

function findBlock(text, uuid) {
  const pattern = new RegExp(
    `^[ \\t]*${uuid}(?:\\s*/\\*[^*]*\\*/)?\\s*=\\s*\\{`,
    'm',
  );
  const match = pattern.exec(text);
  if (!match) {
    return null;
  }
  const openBrace = text.indexOf('{', match.index);
  let depth = 0;
  let inQuotes = false;
  let inComment = false;
  for (let i = openBrace; i < text.length; i++) {
    const ch = text[i];
    const next = text[i + 1];
    if (inComment) {
      if (ch === '*' && next === '/') {
        inComment = false;
        i++;
      }
      continue;
    }
    if (inQuotes) {
      if (ch === '\\') {
        i++;
      } else if (ch === '"') {
        inQuotes = false;
      }
      continue;
    }
    if (ch === '/' && next === '*') {
      inComment = true;
      i++;
      continue;
    }
    if (ch === '"') {
      inQuotes = true;
      continue;
    }
    if (ch === '{') {
      depth++;
    } else if (ch === '}') {
      depth--;
      if (depth === 0) {
        return {
          start: match.index,
          bodyStart: openBrace + 1,
          bodyEnd: i,
          end: i + 1,
          body: text.slice(openBrace + 1, i),
        };
      }
    }
  }
  throw new Error(`Unterminated pbxproj block for ${uuid}`);
}

function insertIntoSection(text, sectionName, entries) {
  if (entries.length === 0) {
    return text;
  }
  const endMarker = `/* End ${sectionName} section */`;
  const idx = text.indexOf(endMarker);
  if (idx !== -1) {
    return `${text.slice(0, idx)}${entries.join('\n')}\n${text.slice(idx)}`;
  }
  const objectsClose = text.lastIndexOf('\n\t};\n\trootObject');
  if (objectsClose === -1) {
    throw new Error(`Could not locate section ${sectionName} in project.pbxproj`);
  }
  const block = `\n/* Begin ${sectionName} section */\n${entries.join('\n')}\n/* End ${sectionName} section */`;
  return `${text.slice(0, objectsClose)}${block}${text.slice(objectsClose)}`;
}

function findLocalPackageRefUuid(text, expectedPath) {
  const sectionStart = text.indexOf(
    '/* Begin XCLocalSwiftPackageReference section */',
  );
  const sectionEnd = text.indexOf(
    '/* End XCLocalSwiftPackageReference section */',
  );
  if (sectionStart === -1 || sectionEnd === -1) {
    return null;
  }
  const section = text.slice(sectionStart, sectionEnd);
  const pattern = /([0-9A-Fa-f]{24})(?:\s*\/\*[^*]*\*\/)?\s*=\s*\{([^}]*)\};/g;
  for (const match of section.matchAll(pattern)) {
    const relMatch = match[2].match(/relativePath\s*=\s*([^;]+);/);
    if (relMatch && unquote(relMatch[1]) === expectedPath) {
      return match[1];
    }
  }
  return null;
}

function findNativeTargetUuid(text, targetName) {
  const sectionStart = text.indexOf('/* Begin PBXNativeTarget section */');
  const sectionEnd = text.indexOf('/* End PBXNativeTarget section */');
  if (sectionStart === -1 || sectionEnd === -1) {
    throw new Error('PBXNativeTarget section not found in project.pbxproj');
  }
  const section = text.slice(sectionStart, sectionEnd);
  const headerPattern =
    /^[ \t]*([0-9A-Fa-f]{24})(?:\s*\/\*[^*]*\*\/)?\s*=\s*\{/gm;
  for (const match of section.matchAll(headerPattern)) {
    const uuid = match[1];
    const block = findBlock(text, uuid);
    if (!block) continue;
    const nameMatch = block.body.match(/\bname\s*=\s*([^;]+);/);
    if (nameMatch && unquote(nameMatch[1]) === targetName) {
      return uuid;
    }
  }
  throw new Error(
    `PBXNativeTarget "${targetName}" not found in project.pbxproj`,
  );
}

function appendToBlockArray(text, blockUuid, key, items) {
  if (items.length === 0) {
    return text;
  }
  const block = findBlock(text, blockUuid);
  if (!block) {
    throw new Error(`Object ${blockUuid} not found`);
  }
  const arrayPattern = new RegExp(
    `(\\b${key}\\s*=\\s*\\()([\\s\\S]*?)(\\n[ \\t]*\\);)`,
  );
  const match = arrayPattern.exec(block.body);
  if (match) {
    const existing = match[2];
    const fresh = items.filter(item => !existing.includes(item.check));
    if (fresh.length === 0) {
      return text;
    }
    const insertion = fresh.map(item => `\n\t\t\t\t${item.line},`).join('');
    const insertAt =
      block.bodyStart + match.index + match[1].length + match[2].length;
    return `${text.slice(0, insertAt)}${insertion}${text.slice(insertAt)}`;
  }
  const lines = items.map(item => `\t\t\t\t${item.line},`).join('\n');
  const field = `\n\t\t\t${key} = (\n${lines}\n\t\t\t);`;
  const insertAt = block.bodyStart + block.body.indexOf(';') + 1;
  return `${text.slice(0, insertAt)}${field}${text.slice(insertAt)}`;
}

function getBuildConfigsByName(text, targetUuid) {
  const targetBlock = findBlock(text, targetUuid);
  const listMatch = targetBlock.body.match(
    /\bbuildConfigurationList\s*=\s*([0-9A-Fa-f]{24})/,
  );
  if (!listMatch) {
    throw new Error(`Target ${targetUuid} has no buildConfigurationList`);
  }
  const listBlock = findBlock(text, listMatch[1]);
  const configsMatch = listBlock.body.match(
    /\bbuildConfigurations\s*=\s*\(([\s\S]*?)\);/,
  );
  if (!configsMatch) {
    throw new Error(
      `Configuration list ${listMatch[1]} has no buildConfigurations`,
    );
  }
  const result = new Map();
  for (const m of configsMatch[1].matchAll(/([0-9A-Fa-f]{24})/g)) {
    const cfgUuid = m[1];
    const cfgBlock = findBlock(text, cfgUuid);
    const nameMatch = cfgBlock.body.match(/\bname\s*=\s*([^;]+);/);
    if (nameMatch) {
      result.set(unquote(nameMatch[1]), cfgUuid);
    }
  }
  return result;
}

function extractBuildSettingsBody(text, configUuid) {
  const cfgBlock = findBlock(text, configUuid);
  const startMatch = /\bbuildSettings\s*=\s*\{/.exec(cfgBlock.body);
  if (!startMatch) {
    throw new Error(`XCBuildConfiguration ${configUuid} has no buildSettings`);
  }
  const openIdx =
    cfgBlock.bodyStart + startMatch.index + startMatch[0].length - 1;
  let depth = 0;
  let inQuotes = false;
  for (let i = openIdx; i < text.length; i++) {
    const ch = text[i];
    if (inQuotes) {
      if (ch === '\\') i++;
      else if (ch === '"') inQuotes = false;
      continue;
    }
    if (ch === '"') {
      inQuotes = true;
      continue;
    }
    if (ch === '{') depth++;
    else if (ch === '}') {
      depth--;
      if (depth === 0) {
        return {
          start: openIdx + 1,
          end: i,
          body: text.slice(openIdx + 1, i),
        };
      }
    }
  }
  throw new Error(`Unterminated buildSettings in ${configUuid}`);
}

function extractArrayValues(settingsBody, key) {
  const arrayMatch = new RegExp(
    `\\b${key}\\s*=\\s*\\(([\\s\\S]*?)\\);`,
  ).exec(settingsBody);
  if (arrayMatch) {
    const values = [];
    for (const token of arrayMatch[1].matchAll(/"(?:\\.|[^"\\])*"|[^,\s()]+/g)) {
      values.push(unquote(token[0]));
    }
    return values;
  }
  const scalarMatch = new RegExp(
    `^[ \\t]*${key}\\s*=\\s*([^;\\n]+);`,
    'm',
  ).exec(settingsBody);
  return scalarMatch ? [unquote(scalarMatch[1])] : [];
}

function mergeBuildSettingsIntoConfig(
  text,
  configUuid,
  scalars,
  arrayAdditions,
) {
  let updated = text;

  for (const [key, entries] of Object.entries(arrayAdditions)) {
    if (entries.length === 0) continue;
    const settings = extractBuildSettingsBody(updated, configUuid);
    const arrayPattern = new RegExp(
      `(\\b${key}\\s*=\\s*\\()([\\s\\S]*?)(\\n[ \\t]*\\);)`,
    );
    const match = arrayPattern.exec(settings.body);
    if (match) {
      const existing = new Set(extractArrayValues(settings.body, key));
      const fresh = entries.filter(value => !existing.has(value));
      if (fresh.length === 0) continue;
      const insertion = fresh
        .map(value => `\n\t\t\t\t\t${quoteIfNeeded(value)},`)
        .join('');
      const insertAt =
        settings.start + match.index + match[1].length + match[2].length;
      updated = `${updated.slice(0, insertAt)}${insertion}${updated.slice(insertAt)}`;
    } else {
      const scalarPattern = new RegExp(
        `(^[ \\t]*)(${key}\\s*=\\s*)([^;\\n]+);`,
        'm',
      );
      const scalarMatch = scalarPattern.exec(settings.body);
      if (scalarMatch) {
        const existingValue = unquote(scalarMatch[3]);
        const fresh = entries.filter(value => value !== existingValue);
        if (fresh.length === 0) continue;
        const all = [existingValue, ...fresh];
        const lines = all
          .map(value => `\t\t\t\t\t${quoteIfNeeded(value)},`)
          .join('\n');
        const replacement = `${scalarMatch[1]}${key} = (\n${lines}\n\t\t\t\t);`;
        const replaceStart = settings.start + scalarMatch.index;
        const replaceEnd = replaceStart + scalarMatch[0].length;
        updated = `${updated.slice(0, replaceStart)}${replacement}${updated.slice(replaceEnd)}`;
      } else {
        const all = ['$(inherited)', ...entries];
        const lines = all
          .map(value => `\t\t\t\t\t${quoteIfNeeded(value)},`)
          .join('\n');
        const block = `\t${key} = (\n${lines}\n\t\t\t\t);\n\t\t\t`;
        updated = `${updated.slice(0, settings.end)}${block}${updated.slice(settings.end)}`;
      }
    }
  }

  for (const {rawKey, rawValue} of scalars) {
    const settings = extractBuildSettingsBody(updated, configUuid);
    if (settings.body.includes(`${rawKey} =`)) {
      continue;
    }
    const line = `\t${rawKey} = ${rawValue};\n\t\t\t`;
    updated = `${updated.slice(0, settings.end)}${line}${updated.slice(settings.end)}`;
  }

  return updated;
}

function findOrCreateFrameworksPhase(text, testTargetUuid, testTargetName) {
  const targetBlock = findBlock(text, testTargetUuid);
  const phasesMatch = targetBlock.body.match(
    /\bbuildPhases\s*=\s*\(([\s\S]*?)\);/,
  );
  if (!phasesMatch) {
    throw new Error(`Target ${testTargetName} has no buildPhases`);
  }
  for (const m of phasesMatch[1].matchAll(/([0-9A-Fa-f]{24})/g)) {
    const phaseUuid = m[1];
    const phaseBlock = findBlock(text, phaseUuid);
    if (
      phaseBlock &&
      /\bisa\s*=\s*PBXFrameworksBuildPhase;/.test(phaseBlock.body)
    ) {
      return {text, phaseUuid};
    }
  }
  const phaseUuid = deterministicUuid(
    `${testTargetName}:PBXFrameworksBuildPhase`,
  );
  const phaseEntry = `\t\t${phaseUuid} /* Frameworks */ = {\n\t\t\tisa = PBXFrameworksBuildPhase;\n\t\t\tbuildActionMask = 2147483647;\n\t\t\tfiles = (\n\t\t\t);\n\t\t\trunOnlyForDeploymentPostprocessing = 0;\n\t\t};`;
  let updated = insertIntoSection(text, 'PBXFrameworksBuildPhase', [
    phaseEntry,
  ]);
  updated = appendToBlockArray(updated, testTargetUuid, 'buildPhases', [
    {check: phaseUuid, line: `${phaseUuid} /* Frameworks */`},
  ]);
  return {text: updated, phaseUuid};
}

export function configureRctIntegrationSpm(pbxprojText, options) {
  const {
    appTargetName = 'RCTIntegrationApp',
    testTargetName = 'RCTIntegrationAppTests',
  } = options;

  let text = pbxprojText;

  const xcframeworksRefUuid = findLocalPackageRefUuid(
    text,
    'build/xcframeworks',
  );
  if (!xcframeworksRefUuid) {
    throw new Error(
      'Expected XCLocalSwiftPackageReference for "build/xcframeworks" (run setup-apple-spm add first)',
    );
  }

  const appTargetUuid = findNativeTargetUuid(text, appTargetName);
  const testTargetUuid = findNativeTargetUuid(text, testTargetName);

  // 1. Attach header-only ReactNative SwiftPM products to the unit-test target so
  //    `import React` resolves cleanly without duplicating static Autolinked binaries.
  const depEntries = [];
  const buildFileEntries = [];
  const targetDepItems = [];
  const frameworkFileItems = [];

  for (const product of HEADER_ONLY_PRODUCTS) {
    const depUuid = deterministicUuid(
      `${testTargetName}:XCSwiftPackageProductDependency:${product}`,
    );
    const buildFileUuid = deterministicUuid(
      `${testTargetName}:PBXBuildFile:${product}`,
    );

    if (!text.includes(depUuid)) {
      depEntries.push(
        `\t\t${depUuid} /* ${product} */ = {\n` +
          `\t\t\tisa = XCSwiftPackageProductDependency;\n` +
          `\t\t\tpackage = ${xcframeworksRefUuid} /* XCLocalSwiftPackageReference "build/xcframeworks" */;\n` +
          `\t\t\tproductName = ${quoteIfNeeded(product)};\n` +
          `\t\t};`,
      );
    }
    if (!text.includes(buildFileUuid)) {
      buildFileEntries.push(
        `\t\t${buildFileUuid} /* ${product} in Frameworks */ = {isa = PBXBuildFile; productRef = ${depUuid} /* ${product} */; };`,
      );
    }
    targetDepItems.push({check: depUuid, line: `${depUuid} /* ${product} */`});
    frameworkFileItems.push({
      check: buildFileUuid,
      line: `${buildFileUuid} /* ${product} in Frameworks */`,
    });
  }

  text = insertIntoSection(text, 'XCSwiftPackageProductDependency', depEntries);
  text = insertIntoSection(text, 'PBXBuildFile', buildFileEntries);
  text = appendToBlockArray(
    text,
    testTargetUuid,
    'packageProductDependencies',
    targetDepItems,
  );

  const phaseResult = findOrCreateFrameworksPhase(
    text,
    testTargetUuid,
    testTargetName,
  );
  text = appendToBlockArray(
    phaseResult.text,
    phaseResult.phaseUuid,
    'files',
    frameworkFileItems,
  );

  // 2. Mirror RN_SPM_* dynamic framework link settings from the host app target onto
  //    the test target so direct references to React.framework (e.g. RCTComponentData)
  //    link cleanly under two-level namespaces.
  const appConfigs = getBuildConfigsByName(text, appTargetUuid);
  const testConfigs = getBuildConfigsByName(text, testTargetUuid);
  for (const [configName, testConfigUuid] of testConfigs) {
    const appConfigUuid = appConfigs.get(configName);
    if (!appConfigUuid) continue;
    const appSettings = extractBuildSettingsBody(text, appConfigUuid);
    const scalars = [];
    for (const match of appSettings.body.matchAll(
      /^[ \t]*("(?:\\.|[^"\\])*"|[A-Za-z0-9_]+)\s*=\s*([^;\n]+);/gm,
    )) {
      const rawKey = match[1].trim();
      if (!unquote(rawKey).startsWith('RN_SPM_')) continue;
      scalars.push({rawKey, rawValue: match[2].trim()});
    }
    const rnLdFlags = extractArrayValues(appSettings.body, 'OTHER_LDFLAGS').filter(
      value => value.startsWith('$(RN_SPM_') && value.endsWith('_BINARY)'),
    );
    const rnFrameworkSearchPaths = extractArrayValues(
      appSettings.body,
      'FRAMEWORK_SEARCH_PATHS',
    ).filter(
      value => value.startsWith('$(RN_SPM_') && value.endsWith('_SEARCH_PATH)'),
    );

    text = mergeBuildSettingsIntoConfig(text, testConfigUuid, scalars, {
      OTHER_LDFLAGS: rnLdFlags,
      FRAMEWORK_SEARCH_PATHS: rnFrameworkSearchPaths,
    });
  }

  return text;
}

function main() {
  const {values} = parseArgs({
    options: {
      xcodeproj: {type: 'string'},
      'app-target': {type: 'string', default: 'RCTIntegrationApp'},
      'test-target': {type: 'string', default: 'RCTIntegrationAppTests'},
    },
  });

  if (!values.xcodeproj) {
    throw new Error('Missing required --xcodeproj <path>');
  }

  const pbxprojPath = join(values.xcodeproj, 'project.pbxproj');
  const original = readFileSync(pbxprojPath, 'utf8');
  const updated = configureRctIntegrationSpm(original, {
    appTargetName: values['app-target'],
    testTargetName: values['test-target'],
  });
  writeFileSync(pbxprojPath, updated, 'utf8');
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  main();
}
