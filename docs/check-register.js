/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

/**
 * Checks the register against the page that renders it.
 *
 * The page is a rendering of the register, and the two had drifted: a row was
 * dropped from the page because its markdown cell had no CWE column, and the
 * headline count of the register did not match the number of rows in its own
 * table. Both were invisible until something counted them.
 *
 * So this counts them. It fails the build when:
 *
 *   - the page and the register do not carry the same defects;
 *   - an id is used twice in either of them;
 *   - the headline of the register disagrees with the table below it;
 *   - the page's prose quotes a count the register does not have.
 *
 * With --tests it also checks the count of tests against the reports of the
 * build. That count depends on the datastores: a build without them skips the
 * datastore-backed tests and runs fewer, so the check belongs in the job that
 * has them - the integration job - and not in the ordinary one.
 *
 * Run it with:  node docs/check-register.js [--tests]
 */
const fs = require('fs');
const path = require('path');

const checkTests = process.argv.includes('--tests');

const docs = __dirname;
const register = fs.readFileSync(path.join(docs, 'DEFECT-REGISTER.md'), 'utf8');
const page = fs.readFileSync(path.join(docs, 'index.html'), 'utf8');

const failures = [];
const fail = message => failures.push(message);

/**
 * The rows of the register's table of defects.
 *
 * A row has six cells - id, severity, CWE, location, defect, status - or
 * five, when it has no CWE cell. The cell that names the CWE is recognised by
 * its shape rather than by its position, which is what makes the difference
 * between a row that is parsed and a row that is dropped.
 */
function registerRows() {
  return register.split(/\r?\n/)
    .filter(line => /^\|\s*\**[A-Z]{2,4}-\d+\**\s*\|/.test(line))
    // The cross-reference table of the deferred upgrades has rows of its own.
    .filter(line => !/^\|\s*\**[A-Z]{2,4}-\d+\**\s*\(/.test(line))
    .map(line => {
      const raw = line.split(/(?<!\\)\|/);
      raw.shift(); // the empty string before the first pipe
      raw.pop(); // the empty string after the last pipe
      const cells = raw.map(c => c.trim());
      const id = cells[0].replace(/\*\*/g, '');
      const severity = cells[1].replace(/\*\*/g, '');
      // A row has six cells, or five when it has no CWE cell.
      const cwe = cells.length === 6 ? cells[2] : '';
      const offset = cells.length === 6 ? 3 : 2;
      return {
        id, severity, cwe,
        location: cells[offset],
        defect: cells[offset + 1],
        status: cells[offset + 2],
        cells: cells.length,
      };
    })
    .filter(row => row.defect !== undefined && row.status !== undefined);
}

/**
 * The ids of the rows the page renders.
 */
function pageIds() {
  return [...page.matchAll(/<td><code>([A-Z]{2,4}-\d+)<\/code><\/td>/g)].map(m => m[1]);
}

const rows = registerRows();
const ids = rows.map(r => r.id);
const onPage = pageIds();

console.log('the register carries ' + rows.length + ' defects');
console.log('the page renders ' + onPage.length + ' rows');

// The same defects on both sides.
const missing = ids.filter(id => !onPage.includes(id));
const extra = onPage.filter(id => !ids.includes(id));
if (missing.length) {
  fail('the page does not carry ' + missing.join(', '));
}
if (extra.length) {
  fail('the page carries ' + extra.join(', ') + ', which the register does not');
}

// No id twice.
for (const [name, list] of [['the register', ids], ['the page', onPage]]) {
  const seen = new Set();
  const twice = list.filter(id => seen.has(id) ? true : (seen.add(id), false));
  if (twice.length) {
    fail('the id ' + [...new Set(twice)].join(', ') + ' is used twice in ' + name);
  }
}

// The headline of the register against the table below it.
const headline = register.split(/\r?\n/).find(line => line.includes('Defects found and fixed'));
const claimed = headline && headline.match(/\*\*(\d+)\*\*/);
if (!claimed) {
  fail('the register does not state how many defects it found');
} else if (Number(claimed[1]) !== rows.length) {
  fail('the register states ' + claimed[1] + ' defects and carries ' + rows.length);
}

// The severity split of the register against the table below it.
const severities = {};
for (const row of rows) {
  severities[row.severity] = (severities[row.severity] || 0) + 1;
}
for (const [severity, count] of Object.entries(severities)) {
  if (severity === '—') {
    continue;
  }
  const stated = headline && headline.match(new RegExp('(\\d+) × ' + severity.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')));
  if (stated && Number(stated[1]) !== count) {
    fail('the register states ' + stated[1] + ' × ' + severity + ' and carries ' + count);
  }
}

// The prose of the page against the register.
const quoted = page.match(/(\d+) of the (\d+) defects were fixed/);
if (!quoted) {
  fail('the page does not say how many defects were fixed');
} else if (Number(quoted[2]) !== rows.length) {
  fail('the page says ' + quoted[2] + ' defects and the register carries ' + rows.length);
} else {
  const fixed = rows.filter(row => /\*\*Fixed\*\*|^\*\*Fixed/.test(row.status)).length;
  if (Number(quoted[1]) !== fixed) {
    fail('the page says ' + quoted[1] + ' defects were fixed and the register carries ' + fixed);
  }
}

// The count of tests against the reports of the build, when there are any.
// A fresh checkout has none, and the count is then simply not checked.
if (checkTests) {
  const reported = countTests();
  if (reported !== null) {
    const stated = register.match(/\*\*(\d+) tests, 0 failures/);
    if (!stated) {
      fail('the register does not state how many tests the build has');
    } else if (Number(stated[1]) !== reported) {
      fail('the register states ' + stated[1] + ' tests and the build ran ' + reported);
    }
  }
}

/**
 * @return the number of tests the reports of the build account for, or
 *         {@code null} when there are no reports to count
 */
function countTests() {
  const reports = [];
  const walk = directory => {
    let entries;
    try {
      entries = fs.readdirSync(directory, { withFileTypes: true });
    } catch (e) {
      return;
    }
    for (const entry of entries) {
      if (!entry.isDirectory()) {
        continue;
      }
      const path = directory + '/' + entry.name;
      if (entry.name === 'surefire-reports') {
        reports.push(path);
      } else if (entry.name !== '.git') {
        walk(path);
      }
    }
  };
  walk(path.dirname(docs));

  let total = 0;
  let failures = 0;
  let errors = 0;
  for (const directory of reports) {
    for (const name of fs.readdirSync(directory)) {
      if (!name.startsWith('TEST-') || !name.endsWith('.xml')) {
        continue;
      }
      const xml = fs.readFileSync(directory + '/' + name, 'utf8');
      const tests = /tests="(\d+)"/.exec(xml);
      const failed = /failures="(\d+)"/.exec(xml);
      const errored = /errors="(\d+)"/.exec(xml);
      if (tests) {
        total += Number(tests[1]);
      }
      if (failed) {
        failures += Number(failed[1]);
      }
      if (errored) {
        errors += Number(errored[1]);
      }
    }
  }
  if (total === 0) {
    return null;
  }
  if (failures || errors) {
    fail('the build reports ' + failures + ' failures and ' + errors + ' errors');
  }
  return total;
}

if (failures.length) {
  console.error('\nthe register and the page disagree:');
  for (const failure of failures) {
    console.error('  - ' + failure);
  }
  process.exit(1);
}
console.log('the register and the page agree');
