import { readFile, readdir, writeFile } from "node:fs/promises";
import { basename, dirname, join, resolve, sep } from "node:path";
import { fileURLToPath } from "node:url";

const scriptDirectory = dirname(fileURLToPath(import.meta.url));
const sourceDirectory = resolve(process.argv[2] ?? join(scriptDirectory, "../../UK Ticketing Mod v1/example-data"));
const outputFile = resolve(process.argv[3] ?? join(scriptDirectory, "v1-migrated-configuration-bundle.json"));
const reportFile = resolve(process.argv[4] ?? join(scriptDirectory, "v1-migrated-network-report.json"));

const fareScales = [
  { source: "0.json", id: "tfl_lu", name: "TfL-LU" },
  { source: "1.json", id: "tfl_lu_nr", name: "TfL-LU(NR)" },
  { source: "2.json", id: "nr", name: "NR" },
  { source: "3.json", id: "nr_t", name: "NR-T" },
  { source: "4.json", id: "tfl_ang", name: "TfL-Ang" },
  { source: "5.json", id: "tfl_eus", name: "TfL-EUS" }
];

const readJson = async (...parts) => JSON.parse(await readFile(join(sourceDirectory, ...parts), "utf8"));
const pomShortNames = JSON.parse(await readFile(join(scriptDirectory, "v1-pom-short-names.json"), "utf8"));

async function filesUnder(directory) {
  const result = [];
  for (const entry of await readdir(directory, { withFileTypes: true })) {
    const path = join(directory, entry.name);
    if (entry.isDirectory()) {
      result.push(...await filesUnder(path));
    } else {
      result.push(path);
    }
  }
  return result.sort();
}

function decodeMessagePack(buffer) {
  // MTR entity files use one top-level MessagePack value; some supplied files have trailing bytes.
  let offset = 0;
  const read = () => {
    const marker = buffer[offset++];
    if (marker <= 0x7f) return marker;
    if (marker >= 0xe0) return marker - 0x100;
    if ((marker & 0xe0) === 0xa0) return string(marker & 0x1f);
    if ((marker & 0xf0) === 0x90) return array(marker & 0x0f);
    if ((marker & 0xf0) === 0x80) return map(marker & 0x0f);
    switch (marker) {
      case 0xc0: return null;
      case 0xc2: return false;
      case 0xc3: return true;
      case 0xca: { const value = buffer.readFloatBE(offset); offset += 4; return value; }
      case 0xcb: { const value = buffer.readDoubleBE(offset); offset += 8; return value; }
      case 0xcc: return buffer[offset++];
      case 0xcd: { const value = buffer.readUInt16BE(offset); offset += 2; return value; }
      case 0xce: { const value = buffer.readUInt32BE(offset); offset += 4; return value; }
      case 0xcf: { const value = buffer.readBigUInt64BE(offset); offset += 8; return value.toString(); }
      case 0xd0: return buffer.readInt8(offset++);
      case 0xd1: { const value = buffer.readInt16BE(offset); offset += 2; return value; }
      case 0xd2: { const value = buffer.readInt32BE(offset); offset += 4; return value; }
      case 0xd3: { const value = buffer.readBigInt64BE(offset); offset += 8; return value.toString(); }
      case 0xd9: return string(buffer[offset++]);
      case 0xda: { const size = buffer.readUInt16BE(offset); offset += 2; return string(size); }
      case 0xdb: { const size = buffer.readUInt32BE(offset); offset += 4; return string(size); }
      case 0xdc: { const size = buffer.readUInt16BE(offset); offset += 2; return array(size); }
      case 0xdd: { const size = buffer.readUInt32BE(offset); offset += 4; return array(size); }
      case 0xde: { const size = buffer.readUInt16BE(offset); offset += 2; return map(size); }
      case 0xdf: { const size = buffer.readUInt32BE(offset); offset += 4; return map(size); }
      default: throw new Error(`Unsupported MessagePack marker 0x${marker.toString(16)} at byte ${offset - 1}.`);
    }
  };
  const string = size => {
    const value = buffer.toString("utf8", offset, offset + size);
    offset += size;
    return value;
  };
  const array = size => Array.from({ length: size }, read);
  const map = size => Object.fromEntries(Array.from({ length: size }, () => [String(read()), read()]));
  return read();
}

function normalizedStationName(name) {
  return name.split("|")[0]
    .toLowerCase()
    .replace(/\b(rail|underground|dlr|minecart) station\b/g, "")
    .replace(/\b(intercity )?airport\b/g, "")
    .replace(/\bdock\b/g, "")
    .replace(/\s+/g, " ")
    .trim();
}

function v1StationMode(station) {
  if (/\bdlr\b/i.test(station.name)) return "DLR";
  if (/\bunderground\b/i.test(station.name)) return "LU";
  if (/\brail\b|\bminecart\b/i.test(station.name)) return "NR";
  return station.fareScale === 0 ? "LU" : "NR";
}

function pomShortName(station) {
  const originalName = station.name.split("|")[0].trim();
  const baseName = originalName.replace(/\s+(?:rail|underground|dlr|minecart) station$/i, "");
  const suffix = baseName === originalName ? "" : ` ${v1StationMode(station)}`;
  const limit = 15 - suffix.length;
  let shortened = "";
  for (const character of baseName) {
    if (shortened.length + character.length > limit) break;
    shortened += character;
  }
  const shortName = Object.hasOwn(pomShortNames, station.id)
    ? pomShortNames[station.id]
    : shortened.trimEnd() + suffix;
  if (typeof shortName !== "string" || !shortName.trim() || shortName.length > 15) {
    throw new Error(`Invalid POM short name for station ${station.id}.`);
  }
  return shortName;
}

function routeMode(route) {
  if (route.transportMode !== "TRAIN") return null;
  const operator = route.name.split("||")[0].split("|")[0].trim();
  if (/^dlr$/i.test(operator)) return "DLR";
  if (/national rail|tfn rail/i.test(operator)) return "NR";
  return "LU";
}

function serviceGroup(route, mode) {
  const operator = route.name.split("||")[0].split("|")[0].trim();
  return `${mode.toLowerCase()}-${operator.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "")}`;
}

function median(values) {
  const sorted = [...values].sort((left, right) => left - right);
  const middle = Math.floor(sorted.length / 2);
  return sorted.length % 2 === 0
    ? (sorted[middle - 1] + sorted[middle]) / 2
    : sorted[middle];
}

function roundedFareZone(value) {
  return Math.min(9, Math.max(1, Math.round(value * 2) / 2));
}

function zoneRange(key) {
  const [low, high] = key.split("-").map(Number);
  return Array.from({ length: high - low + 1 }, (_, index) => low + index);
}

function stationZones(zone) {
  if (Number.isInteger(zone)) {
    return [zone];
  }
  return [Math.floor(zone), Math.ceil(zone)];
}

function discountId(sourceName) {
  if (!sourceName) {
    return "adult";
  }
  return sourceName.toLowerCase();
}

function fareRows(scale, source) {
  const rows = [];
  for (const [tableName, table] of Object.entries(source)) {
    const match = /^(peak|offPeak)(?:-(.+))?$/.exec(tableName);
    if (!match || typeof table !== "object" || Array.isArray(table)) {
      continue;
    }
    for (const [zones, amountPence] of Object.entries(table)) {
      rows.push({
        zones: zoneRange(zones),
        fareScale: scale.id,
        discount: discountId(match[2]),
        peakStatus: match[1] === "peak" ? "PEAK" : "OFF_PEAK",
        amountPence
      });
    }
  }
  return rows;
}

function capRows(source) {
  const rows = [];
  for (const [key, amountPence] of Object.entries(source)) {
    const match = /^(\d+)-(peak|offPeak)(?:-(.+))?$/.exec(key);
    if (!match) {
      continue;
    }
    const maximumZone = Number(match[1]);
    if (maximumZone === 0 && match[2] === "offPeak") {
      continue;
    }
    rows.push({
      capIdentity: maximumZone === 0 ? "bus_tram_daily" : match[2] === "peak" ? "all_day" : "off_peak",
      zones: maximumZone === 0 ? [] : Array.from({ length: maximumZone }, (_, index) => index + 1),
      discount: discountId(match[3]),
      amountPence
    });
  }
  return rows;
}

const stationRoot = join(sourceDirectory, "station");
const stationDirectories = (await readdir(stationRoot, { withFileTypes: true }))
  .filter(entry => entry.isDirectory())
  .map(entry => entry.name)
  .sort();
const stationSources = await Promise.all(stationDirectories.map(async id => ({
  id,
  ...JSON.parse(await readFile(join(stationRoot, id, "config.json"), "utf8"))
})));
const fareScaleSources = await Promise.all(fareScales.map(async scale => ({
  scale,
  source: await readJson("tfl_fare_tables", scale.source)
})));
const fareScaleByCode = new Map(fareScaleSources.map(({ scale, source }) => [Number(basename(scale.source, ".json")), {
  code: Number(basename(scale.source, ".json")),
  id: scale.id,
  absorption: source.absorption ?? [],
  fallBack: source.fallBack ?? null
}]));

function absorbs(fareScaleCode, absorbedCode) {
  return fareScaleCode === absorbedCode
    || fareScaleByCode.get(fareScaleCode)?.absorption.includes(absorbedCode) === true;
}

function normaliseFareScale(leftCode, rightCode) {
  if (leftCode === rightCode) return leftCode;
  if (absorbs(leftCode, rightCode)) return leftCode;
  if (absorbs(rightCode, leftCode)) return rightCode;
  const leftFallback = fareScaleByCode.get(leftCode)?.fallBack;
  const rightFallback = fareScaleByCode.get(rightCode)?.fallBack;
  if (leftFallback != null && rightFallback != null) {
    if (absorbs(leftFallback, rightFallback)) return leftFallback;
    if (absorbs(rightFallback, leftFallback)) return rightFallback;
  }
  return null;
}

function normaliseFareScales(codes) {
  const uniqueCodes = [...new Set(codes)].sort((left, right) => left - right);
  if (uniqueCodes.length === 0) return null;
  return uniqueCodes.slice(1).reduce((result, code) => {
    if (result == null) return null;
    return normaliseFareScale(result, code);
  }, uniqueCodes[0]);
}

function fareScaleId(code) {
  const scale = fareScaleByCode.get(code);
  if (scale == null) throw new Error(`Unknown v1 fare scale ${code}.`);
  return scale.id;
}

function fareScaleAttribute(code) {
  return `v1_fare_scale_${code}`;
}

function fareScaleCodeFromAttribute(attribute) {
  const match = /^v1_fare_scale_(\d+)$/.exec(attribute);
  return match == null ? null : Number(match[1]);
}

function fareScaleForAttributes(attributes) {
  const code = normaliseFareScales([...new Set(attributes)]
    .map(fareScaleCodeFromAttribute)
    .filter(value => value != null));
  return code == null ? null : fareScaleId(code);
}
const general = await readJson("tfl_fare_tables", "general.json");
const capSource = await readJson("tfl_fare_tables", "cap.json");

const mtrRoot = join(sourceDirectory, "mtr-mod");
const mtrEntities = async kind => Promise.all((await filesUnder(join(mtrRoot, kind)))
  .map(async file => decodeMessagePack(await readFile(file))));
const [mtrStations, mtrPlatforms, mtrRoutes] = await Promise.all([
  mtrEntities("stations"),
  mtrEntities("platforms"),
  mtrEntities("routes")
]);
const mtrPlatformById = new Map(mtrPlatforms.map(platform => [String(platform.id), platform]));

const platformStations = new Map();
for (const platform of mtrPlatforms) {
  const x = (platform.position1.x + platform.position2.x) / 2;
  const z = (platform.position1.z + platform.position2.z) / 2;
  const containing = mtrStations.filter(station =>
    x >= Math.min(station.position1.x, station.position2.x)
      && x <= Math.max(station.position1.x, station.position2.x)
      && z >= Math.min(station.position1.z, station.position2.z)
      && z <= Math.max(station.position1.z, station.position2.z));
  containing.sort((left, right) => {
    const leftArea = Math.abs(left.position2.x - left.position1.x) * Math.abs(left.position2.z - left.position1.z);
    const rightArea = Math.abs(right.position2.x - right.position1.x) * Math.abs(right.position2.z - right.position1.z);
    return leftArea - rightArea;
  });
  if (containing.length > 0) {
    platformStations.set(String(platform.id), containing[0]);
  }
}

const stationCandidatesByName = new Map();
const stationSourceById = new Map(stationSources.map(station => [station.id, station]));
for (const station of stationSources) {
  const key = normalizedStationName(station.name);
  stationCandidatesByName.set(key, [...stationCandidatesByName.get(key) ?? [], station]
    .sort((left, right) => left.id.localeCompare(right.id)));
}

const v1StationAliasesByMtrId = new Map([
  ["-3264623958753601309", "BLV"],
  ["5750677927300462870", "HKM"],
  ["-2468383472212714293", "HLP"],
  ["3436577137825670566", "HRE"],
  ["-6462646387267947865", "MDN"],
  ["966373489006671174", "MFG"],
  ["7159540558632698752", "NLK"],
  ["2514196499510819103", "OCT"],
  ["-7452602364023968492", "SOH"],
  ["-674736303624016971", "STV"],
  ["-2448779674159669448", "SWJ"],
  ["5842620427790245367", "WCG"],
  ["-1069084964191857753", "WCR"],
  ["-1677387549544163263", "WEE"]
]);

function farewiseStationFor(mtrStation, mode) {
  const alias = v1StationAliasesByMtrId.get(String(mtrStation.id));
  if (alias != null) {
    return stationSourceById.get(alias);
  }
  const candidates = stationCandidatesByName.get(normalizedStationName(mtrStation.name)) ?? [];
  return candidates.find(candidate => v1StationMode(candidate) === mode)
    ?? candidates.find(candidate => mode === "LU" && v1StationMode(candidate) === "DLR")
    ?? candidates[0]
    ?? null;
}

const trainRoutes = mtrRoutes.flatMap(route => {
  const mode = routeMode(route);
  if (mode == null) {
    return [];
  }
  const sequence = [];
  for (let index = 0; index < route.routePlatformData.length; index++) {
    const platformId = String(route.routePlatformData[index].platformId);
    const mtrStation = platformStations.get(platformId);
    if (mtrStation == null || String(sequence.at(-1)?.mtrStation.id) === String(mtrStation.id)) {
      continue;
    }
    sequence.push({ mtrStation, platform: mtrPlatformById.get(platformId), platformIndex: index });
  }
  return [{ route, mode, group: serviceGroup(route, mode), sequence }];
});

const zoneObservationsByMtrStation = new Map();
for (const routeData of trainRoutes) {
  const anchors = routeData.sequence.map(row => farewiseStationFor(row.mtrStation, routeData.mode));
  if (!anchors.some(Boolean)) {
    continue;
  }
  for (let index = 0; index < routeData.sequence.length; index++) {
    if (anchors[index] != null) {
      continue;
    }
    let left = index - 1;
    while (left >= 0 && anchors[left] == null) left--;
    let right = index + 1;
    while (right < anchors.length && anchors[right] == null) right++;
    if (left < 0 && right >= anchors.length) {
      continue;
    }
    let inferredZone;
    if (left < 0) {
      inferredZone = anchors[right].zone;
    } else if (right >= anchors.length) {
      inferredZone = anchors[left].zone;
    } else {
      const progress = (index - left) / (right - left);
      inferredZone = anchors[left].zone + ((anchors[right].zone - anchors[left].zone) * progress);
    }
    const leftFareScale = left < 0 ? null : anchors[left].fareScale;
    const rightFareScale = right >= anchors.length ? null : anchors[right].fareScale;
    const inferredFareScale = leftFareScale == null
      ? rightFareScale
      : rightFareScale == null ? leftFareScale : normaliseFareScale(leftFareScale, rightFareScale);
    if (inferredFareScale == null) {
      throw new Error(`Could not infer a v1 fare scale for MTR station ${routeData.sequence[index].mtrStation.name}.`);
    }
    const mtrStationId = String(routeData.sequence[index].mtrStation.id);
    const observations = zoneObservationsByMtrStation.get(mtrStationId) ?? [];
    observations.push({
      route: routeData.route.name,
      serviceGroup: routeData.group,
      inferredFareScaleCode: inferredFareScale,
      inferredFareScale: fareScaleId(inferredFareScale),
      inferredZone: Number(inferredZone.toFixed(3)),
      leftAnchor: left < 0 ? null : anchors[left].id,
      rightAnchor: right >= anchors.length ? null : anchors[right].id
    });
    zoneObservationsByMtrStation.set(mtrStationId, observations);
  }
}

const mtrStationById = new Map(mtrStations.map(station => [String(station.id), station]));
const retainedV1StationAliases = [...v1StationAliasesByMtrId.entries()]
  .map(([sourceMtrStationId, stationCode]) => {
    const mtrStation = mtrStationById.get(sourceMtrStationId);
    const station = stationSourceById.get(stationCode);
    return {
      sourceMtrStationId,
      sourceMtrStationName: mtrStation.name.split("|")[0].trim(),
      stationCode,
      stationName: station.name,
      zones: stationZones(station.zone),
      fareScaleCode: station.fareScale,
      fareScale: fareScaleId(station.fareScale)
    };
  })
  .sort((left, right) => left.stationCode.localeCompare(right.stationCode));
const v1StyleStationCodesByMtrId = new Map([
  ["-1600150705527178779", "ACV"],
  ["-6639232634225615237", "AFT"],
  ["-4656604118870095185", "BDB"],
  ["9009485471511671850", "BDC"],
  ["6540716786785570103", "BMF"],
  ["-9094714960014688978", "CND"],
  ["-7686319957134272482", "CWU"],
  ["7615093418124661879", "DOV"],
  ["-4067475107220861632", "DMT"],
  ["-344091983093173974", "DSV"],
  ["5374593410595330379", "DSV2"],
  ["-8887813886811384687", "EDL"],
  ["9203136704103330601", "FCL"],
  ["-8155674954123621359", "GED"],
  ["-6175441033411515347", "GCG2"],
  ["4971961573269601873", "HOP"],
  ["-509488187802705237", "JPL"],
  ["460488803315710620", "LIG"],
  ["-6536702991160240949", "MH2"],
  ["8911209524469519635", "MOS"],
  ["7729899422193897217", "MFD"],
  ["-3447438724174766392", "MRL"],
  ["-3463122647543604487", "MRM"],
  ["-4873266593551813022", "NXS"],
  ["1387561236619084572", "NEA"],
  ["826988784230130318", "NGH"],
  ["8945878984652576178", "OVE"],
  ["8494141150783300187", "OCA"],
  ["-3214646360973401914", "OCC"],
  ["2666138650873675434", "OCM"],
  ["-4984917822952226753", "OVH"],
  ["-7741682746997499247", "RDW"],
  ["-2009623760544765971", "SDL"],
  ["4209262947301524437", "SLA"],
  ["-7533462125399343865", "SLS"],
  ["1891459760476083268", "SNS"],
  ["8640907413199962533", "SWB"],
  ["7414085427602167702", "SNP"],
  ["4962117547702617930", "TCR"],
  ["104744526001342555", "WGE"],
  ["7064818110015662216", "WIM"]
]);
const generatedStationAssignments = [...zoneObservationsByMtrStation.entries()]
  .map(([mtrStationId, observations]) => {
    const mtrStation = mtrStationById.get(mtrStationId);
    const stationCode = v1StyleStationCodesByMtrId.get(mtrStationId);
    if (stationCode == null) {
      throw new Error(`Missing v1-style station code for MTR station ${mtrStation.name}.`);
    }
    const observationsByServiceGroup = new Map();
    for (const observation of observations) {
      observationsByServiceGroup.set(observation.serviceGroup, [
        ...observationsByServiceGroup.get(observation.serviceGroup) ?? [],
        observation
      ]);
    }
    const serviceGroupZoneEstimates = [...observationsByServiceGroup.entries()]
      .map(([serviceGroup, groupObservations]) => ({
        serviceGroup,
        inferredZone: Number(median(groupObservations.map(observation => observation.inferredZone)).toFixed(3)),
        inferredFareScaleCode: normaliseFareScales(groupObservations
          .map(observation => observation.inferredFareScaleCode))
      }))
      .sort((left, right) => left.serviceGroup.localeCompare(right.serviceGroup));
    const zone = roundedFareZone(median(serviceGroupZoneEstimates.map(estimate => estimate.inferredZone)));
    const assignedFareScaleCode = normaliseFareScales(serviceGroupZoneEstimates
      .map(estimate => estimate.inferredFareScaleCode));
    if (assignedFareScaleCode == null) {
      throw new Error(`Could not combine v1 fare-scale evidence for MTR station ${mtrStation.name}.`);
    }
    for (const estimate of serviceGroupZoneEstimates) {
      estimate.inferredFareScale = fareScaleId(estimate.inferredFareScaleCode);
    }
    return {
      id: stationCode,
      sourceMtrStationId: mtrStationId,
      name: mtrStation.name.split("|")[0].trim(),
      zone,
      zones: stationZones(zone),
      fareScale: assignedFareScaleCode,
      assignedFareScaleCode,
      assignedFareScale: fareScaleId(assignedFareScaleCode),
      serviceGroupZoneEstimates,
      observations: observations.sort((left, right) => left.route.localeCompare(right.route)
        || left.serviceGroup.localeCompare(right.serviceGroup))
    };
  })
  .sort((left, right) => left.name.localeCompare(right.name) || left.id.localeCompare(right.id));
const farewiseStationCodes = new Set(stationSources.map(station => station.id));
for (const assignment of generatedStationAssignments) {
  if (!/^[A-Z0-9]+$/.test(assignment.id) || !farewiseStationCodes.add(assignment.id)) {
    throw new Error(`Invalid or duplicate v1-style station code ${assignment.id}.`);
  }
}
if (generatedStationAssignments.length !== v1StyleStationCodesByMtrId.size) {
  throw new Error("The v1-style station-code map contains unused assignments.");
}
const generatedStationByMtrId = new Map(generatedStationAssignments
  .map(assignment => [assignment.sourceMtrStationId, assignment]));

const highSpeedPlatformSplitSpecifications = [
  { sourceMtrStationId: "3715686563747935747", baseStationId: "ICC" },
  { sourceMtrStationId: "-6091659441180282095", baseStationId: "NNV" },
  { sourceMtrStationId: "-4873266593551813022", baseStationId: "NXS" },
  { sourceMtrStationId: "-3214646360973401914", baseStationId: "OCC" }
];
const baseStationById = new Map([...stationSources, ...generatedStationAssignments]
  .map(station => [station.id, station]));
const splitFarewiseStations = highSpeedPlatformSplitSpecifications.map(specification => {
  const baseStation = baseStationById.get(specification.baseStationId);
  if (baseStation == null) {
    throw new Error(`Missing base farewise station ${specification.baseStationId} for H-platform split.`);
  }
  return {
    ...specification,
    id: `${baseStation.id}H`,
    name: `${baseStation.name.split("|")[0].replace(/ (Rail|Underground|DLR|Minecart) Station$/i, "")} H platforms`,
    zone: baseStation.zone,
    zones: stationZones(baseStation.zone),
    fareScale: 2,
    assignedFareScale: fareScaleId(2),
    platformPattern: "^H(?:S)?[0-9]+$"
  };
});
const splitFarewiseStationByMtrId = new Map(splitFarewiseStations
  .map(station => [station.sourceMtrStationId, station]));

function assignedFarewiseStation(row, mode) {
  const splitStation = splitFarewiseStationByMtrId.get(String(row.mtrStation.id));
  if (splitStation != null && /^H(?:S)?\d+$/i.test(row.platform?.name ?? "")) {
    return splitStation;
  }
  return farewiseStationFor(row.mtrStation, mode)
    ?? generatedStationByMtrId.get(String(row.mtrStation.id))
    ?? null;
}

const allStationSources = [...stationSources, ...generatedStationAssignments, ...splitFarewiseStations];
const stationById = new Map(allStationSources.map(station => [station.id, station]));
const nodeById = new Map();
function nodeFor(station, group) {
  const id = `${station.id}-${group}`;
  nodeById.set(id, { id, station: station.id, kind: "PLATFORM_GROUP" });
  return id;
}

const edgeByKey = new Map();
for (const routeData of trainRoutes) {
  const sequence = [];
  for (const row of routeData.sequence) {
    const station = assignedFarewiseStation(row, routeData.mode);
    if (station == null || sequence.at(-1)?.station.id === station.id) {
      continue;
    }
    sequence.push({ station, platformIndex: row.platformIndex });
  }
  for (let index = 1; index < sequence.length; index++) {
    const previous = sequence[index - 1];
    const current = sequence[index];
    const [from, to] = [previous.station.id, current.station.id].sort();
    const key = `${routeData.group}|${from}|${to}`;
    const endpointZones = [
      ...stationZones(previous.station.zone),
      ...stationZones(current.station.zone)
    ];
    const lowZone = Math.min(...endpointZones);
    const highZone = Math.max(...endpointZones);
    const edgeFareScaleCode = normaliseFareScale(previous.station.fareScale, current.station.fareScale);
    if (edgeFareScaleCode == null) {
      throw new Error(`Could not normalise v1 fare scales for edge ${previous.station.id}-${current.station.id}.`);
    }
    const candidate = {
      id: `mtr-${routeData.group}-${from}-${to}`,
      fromNode: nodeFor(previous.station, routeData.group),
      toNode: nodeFor(current.station, routeData.group),
      directional: false,
      serviceGroup: routeData.group,
      zonesTraversed: zoneRange(`${lowZone}-${highZone}`),
      zoneSequence: zoneRange(`${lowZone}-${highZone}`),
      weight: Math.max(1, current.platformIndex - previous.platformIndex),
      tariffAttributes: [fareScaleAttribute(edgeFareScaleCode)],
      inService: true
    };
    const existing = edgeByKey.get(key);
    if (existing == null || candidate.weight < existing.weight) {
      edgeByKey.set(key, candidate);
    }
  }
}
const serviceEdges = [...edgeByKey.values()].sort((left, right) => left.id.localeCompare(right.id));

const osiLinks = [];
const stationConfigFiles = (await filesUnder(stationRoot))
  .filter(file => file.includes(`${sep}configs${sep}`) && file.endsWith(".json"));
for (const file of stationConfigFiles) {
  const relativeParts = file.slice(stationRoot.length + 1).split("/");
  const sourceStation = relativeParts[0];
  const sourceConfiguration = `${sourceStation}-${basename(file, ".json")}`;
  const configuration = JSON.parse(await readFile(file, "utf8"));
  for (const [destinationConfiguration, windowMilliseconds] of Object.entries(configuration.osiList ?? {})) {
    const destinationStation = destinationConfiguration.split("-")[0];
    if (sourceStation === destinationStation || !stationById.has(destinationStation)) {
      continue;
    }
    osiLinks.push({
      id: `v1-${sourceConfiguration}-to-${destinationConfiguration}`,
      fromStation: sourceStation,
      toStation: destinationStation,
      directional: true,
      windowSeconds: Math.floor(windowMilliseconds / 1000),
      weight: 1,
      routeDemonstrationEligible: true,
      demonstratesStations: [destinationStation],
      inService: true
    });
  }
}
for (const splitStation of splitFarewiseStations) {
  for (const [fromStation, toStation] of [
    [splitStation.baseStationId, splitStation.id],
    [splitStation.id, splitStation.baseStationId]
  ]) {
    osiLinks.push({
      id: `planned-${fromStation}-to-${toStation}`,
      fromStation,
      toStation,
      directional: true,
      windowSeconds: 900,
      weight: 1,
      routeDemonstrationEligible: true,
      demonstratesStations: [toStation],
      inService: true
    });
  }
}
osiLinks.sort((left, right) => left.id.localeCompare(right.id));

const usedStationIds = new Set(osiLinks.flatMap(link => [link.fromStation, link.toStation]));
for (const edge of serviceEdges) {
  usedStationIds.add(nodeById.get(edge.fromNode).station);
  usedStationIds.add(nodeById.get(edge.toNode).station);
}
const stations = allStationSources
  .filter(station => usedStationIds.has(station.id))
  .map(station => ({
    id: station.id,
    name: station.name,
    pomShortName: pomShortName(station),
    zones: stationZones(station.zone)
  }))
  .sort((left, right) => left.id.localeCompare(right.id));

for (const stationId of usedStationIds) {
  if (![...nodeById.values()].some(node => node.station === stationId)) {
    nodeById.set(`${stationId}-network`, {
      id: `${stationId}-network`,
      station: stationId,
      kind: "PLATFORM_GROUP"
    });
  }
}
const networkNodes = [...nodeById.values()].sort((left, right) => left.id.localeCompare(right.id));
const nodesByStation = new Map();
for (const node of networkNodes) {
  nodesByStation.set(node.station, [...nodesByStation.get(node.station) ?? [], node]
    .sort((left, right) => left.id.localeCompare(right.id)));
}
const transferEdges = [];
for (const [stationId, nodes] of nodesByStation) {
  for (let left = 0; left < nodes.length; left++) {
    for (let right = left + 1; right < nodes.length; right++) {
      transferEdges.push({
        id: `transfer-${stationId}-${left + 1}-${right + 1}`,
        interchangeName: stationById.get(stationId).name,
        fromNode: nodes[left].id,
        toNode: nodes[right].id,
        directional: false,
        requiresTap: false,
        weight: 1,
        inService: true
      });
    }
  }
}
transferEdges.sort((left, right) => left.id.localeCompare(right.id));
const stationCharges = stations.flatMap(station => [
  { station: station.id, discount: "adult", peakStatus: "PEAK", chargePence: 1030, thresholdPence: 240 },
  { station: station.id, discount: "adult", peakStatus: "OFF_PEAK", chargePence: 695, thresholdPence: 200 }
]);
const noEntryExitCharges = stations.flatMap(station => [
  { station: station.id, discount: "adult", peakStatus: "PEAK", chargePence: 930, thresholdPence: -200 },
  { station: station.id, discount: "adult", peakStatus: "OFF_PEAK", chargePence: 595, thresholdPence: -200 }
]);

const edgeFareScaleCodes = [...new Set(serviceEdges
  .flatMap(edge => edge.tariffAttributes)
  .map(fareScaleCodeFromAttribute))]
  .sort((left, right) => left - right);
const fareScaleRules = [];
for (let mask = 1; mask < (1 << edgeFareScaleCodes.length); mask++) {
  const codes = edgeFareScaleCodes.filter((unused, index) => (mask & (1 << index)) !== 0);
  const attributes = codes.map(fareScaleAttribute);
  fareScaleRules.push({
    id: `v1-exact-${codes.join("-")}`,
    fareScale: fareScaleId(normaliseFareScales(codes)),
    priority: 10,
    requiredAnyAttributes: [],
    requiredAllAttributes: attributes,
    permittedAttributes: attributes
  });
}
fareScaleRules.push({
  id: "osi-only-tfl-v1-fallback",
  fareScale: "tfl_lu",
  priority: 20,
  requiredAnyAttributes: [],
  requiredAllAttributes: [],
  permittedAttributes: []
});

const snapshot = {
  schemaVersion: 1,
  snapshotId: "v1-migrated-example",
  validFrom: "2025-01-01",
  fareScales: fareScaleSources.map(({ scale, source }) => ({
    id: scale.id,
    name: source.fareScaleName ?? scale.name,
    family: "V1_Z1_9"
  })),
  stations,
  stationGroups: [],
  transportNetwork: {
    nodes: networkNodes,
    serviceEdges,
    transferEdges,
    osiLinks,
    pinkReaders: [],
    routeGenerationPolicy: {
      defaultPathStrategy: "LOWEST_WEIGHT",
      alternativePathStrategy: "BOUNDED_K_SHORTEST",
      reasonablenessStrategy: "CONFIGURED_BOUNDS",
      maxAlternatives: 8,
      maxWeightRatioToDefault: 2.0,
      maxAdditionalTransfers: 3,
      maxOsiLinks: 2,
      requireObservableEvidenceForAlternativeFare: true,
      collapseEquivalentFareCandidates: true
    }
  },
  fareScaleRules,
  fareTable: fareScaleSources.flatMap(({ scale, source }) => fareRows(scale, source)),
  stationPairFares: [],
  routeDescriptions: [],
  fareRouteCandidates: [],
  routePricing: [],
  alternativeFares: [],
  entryCharges: stationCharges,
  noEntryExitCharges,
  maximumJourneyTimePolicy: {
    profile: "REAL_WORLD_LIKE",
    baseChunkSeconds: 600,
    weekdayDaytimeBaseExtraSeconds: 3600,
    weekdayEveningSaturdayMultiplier: 1.1,
    sundayPublicHolidayMultiplier: 1.2,
    roundUpToSeconds: 300,
    dualZonedStationExtraChunks: 1,
    useHighestReasonableRouteChunkCount: true,
    zonesOneToNineUseZonalChunks: true,
    beyondZoneNineStrategy: "EXPLICIT_OVERRIDE_REQUIRED",
    minimumAllowanceSeconds: 4200,
    extraChunks: []
  },
  maximumJourneyTimeOverrides: [],
  capIdentities: [
    {
      id: "bus_tram_daily", accountingWindow: "RAILWAY_DAY", zonal: false,
      applicabilityRules: [{
        id: "bus-tram-all-day",
        eligibleJourneys: [
          { kind: "BUS", capZoneCondition: "ANY" },
          { kind: "TRAM", capZoneCondition: "ANY" }
        ],
        calendarSelectors: ["ANY"], startRailwayTime: "04:30", endRailwayTime: "04:30_NEXT_DAY",
        farePeakStatuses: ["ANY"]
      }]
    },
    {
      id: "all_day", accountingWindow: "RAILWAY_DAY", zonal: true,
      applicabilityRules: [{
        id: "all-day-anytime",
        eligibleJourneys: [
          { kind: "RAIL", capZoneCondition: "CAP_HAS_ZONES" },
          { kind: "BUS", capZoneCondition: "ANY" },
          { kind: "TRAM", capZoneCondition: "ANY" }
        ],
        calendarSelectors: ["ANY"], startRailwayTime: "04:30", endRailwayTime: "04:30_NEXT_DAY",
        farePeakStatuses: ["ANY"]
      }]
    },
    {
      id: "off_peak", accountingWindow: "RAILWAY_DAY", zonal: true,
      applicabilityRules: [
        {
          id: "off-peak-weekday-rail",
          eligibleJourneys: [{ kind: "RAIL", capZoneCondition: "CAP_HAS_ZONES" }],
          calendarSelectors: ["WEEKDAY_NON_PUBLIC_HOLIDAY"],
          startRailwayTime: "09:27", endRailwayTime: "04:30_NEXT_DAY", farePeakStatuses: ["OFF_PEAK"]
        },
        {
          id: "off-peak-weekend-holiday-rail",
          eligibleJourneys: [{ kind: "RAIL", capZoneCondition: "CAP_HAS_ZONES" }],
          calendarSelectors: ["SATURDAY", "SUNDAY", "PUBLIC_HOLIDAY"],
          startRailwayTime: "04:30", endRailwayTime: "04:30_NEXT_DAY", farePeakStatuses: ["ANY"]
        },
        {
          id: "off-peak-bus-tram",
          eligibleJourneys: [
            { kind: "BUS", capZoneCondition: "ANY" },
            { kind: "TRAM", capZoneCondition: "ANY" }
          ],
          calendarSelectors: ["ANY"], startRailwayTime: "04:30", endRailwayTime: "04:30_NEXT_DAY",
          farePeakStatuses: ["ANY"]
        }
      ]
    }
  ],
  capLevels: capRows(capSource),
  busTramFares: [
    { mode: "BUS", discount: "adult", amountPence: general.busTramSingle },
    { mode: "TRAM", discount: "adult", amountPence: general.busTramSingle }
  ],
  hopperWindowSeconds: Math.floor(general.hopperTimePeriod / 1000),
  tramEligibleTravelcardZones: [3, 4, 5, 6],
  publicHolidays: []
};

function graphEdges() {
  return [
    ...serviceEdges.map(edge => ({ ...edge, kind: "SERVICE", zones: edge.zonesTraversed, attributes: edge.tariffAttributes })),
    ...transferEdges.map(edge => ({ ...edge, kind: "TRANSFER", zones: [], attributes: [] }))
  ];
}

function shortestPath(edges, start, destination, excludedIds) {
  const adjacency = new Map();
  for (const edge of edges) {
    if (excludedIds.has(edge.id)) continue;
    adjacency.set(edge.fromNode, [...adjacency.get(edge.fromNode) ?? [], { edge, to: edge.toNode }]);
    if (!edge.directional) {
      adjacency.set(edge.toNode, [...adjacency.get(edge.toNode) ?? [], { edge, to: edge.fromNode }]);
    }
  }
  const queue = [{ node: start, weight: 0 }];
  const best = new Map([[start, 0]]);
  const previous = new Map();
  while (queue.length > 0) {
    queue.sort((left, right) => left.weight - right.weight || left.node.localeCompare(right.node));
    const current = queue.shift();
    if (current.weight !== best.get(current.node)) continue;
    if (current.node === destination) break;
    for (const step of adjacency.get(current.node) ?? []) {
      const weight = current.weight + step.edge.weight;
      if (weight >= (best.get(step.to) ?? Number.POSITIVE_INFINITY)) continue;
      best.set(step.to, weight);
      previous.set(step.to, { from: current.node, edge: step.edge });
      queue.push({ node: step.to, weight });
    }
  }
  if (!best.has(destination)) return null;
  const path = [];
  let node = destination;
  while (node !== start) {
    const step = previous.get(node);
    if (step == null) return null;
    path.push(step.edge);
    node = step.from;
  }
  return { weight: best.get(destination), edges: path.reverse() };
}

function shortestStationPath(edges, origin, destination) {
  let result = null;
  for (const start of nodesByStation.get(origin) ?? []) {
    for (const end of nodesByStation.get(destination) ?? []) {
      const candidate = shortestPath(edges, start.id, end.id, new Set());
      if (candidate != null && (result == null || candidate.weight < result.weight)) {
        result = candidate;
      }
    }
  }
  return result;
}

function pathPricing(edges) {
  const zones = [...new Set(edges.flatMap(edge => edge.zones))].sort((left, right) => left - right);
  const fareScale = fareScaleForAttributes(edges.flatMap(edge => edge.attributes));
  const amounts = {};
  if (fareScale != null) {
    for (const peakStatus of ["PEAK", "OFF_PEAK"]) {
      const row = snapshot.fareTable.find(fare => fare.discount === "adult"
        && fare.peakStatus === peakStatus
        && fare.fareScale === fareScale
        && fare.zones.join(",") === zones.join(","));
      amounts[peakStatus] = row?.amountPence ?? null;
    }
  }
  return { zones, fareScale, adultAmountPence: amounts };
}

function pathFareTable(edges) {
  const zones = [...new Set(edges.flatMap(edge => edge.zones ?? []))].sort((left, right) => left - right);
  const fareScale = fareScaleForAttributes(edges.flatMap(edge => edge.attributes ?? []));
  const fares = snapshot.fareTable
    .filter(fare => fare.fareScale === fareScale && fare.zones.join(",") === zones.join(","))
    .map(fare => ({
      discount: fare.discount,
      peakStatus: fare.peakStatus,
      amountPence: fare.amountPence
    }))
    .sort((left, right) => left.discount.localeCompare(right.discount)
      || left.peakStatus.localeCompare(right.peakStatus));
  return { zones, fareScale, fares };
}

function pinkReaderFindings() {
  const edges = graphEdges();
  const serviceByNode = new Map();
  for (const edge of edges.filter(edge => edge.kind === "SERVICE")) {
    serviceByNode.set(edge.fromNode, [...serviceByNode.get(edge.fromNode) ?? [], { edge, to: edge.toNode }]);
    if (!edge.directional) {
      serviceByNode.set(edge.toNode, [...serviceByNode.get(edge.toNode) ?? [], { edge, to: edge.fromNode }]);
    }
  }
  const recommendations = [];
  for (const transfer of transferEdges) {
    const stationId = nodeById.get(transfer.fromNode).station;
    const excludedTransfers = new Set(transferEdges
      .filter(edge => nodeById.get(edge.fromNode).station === stationId)
      .map(edge => edge.id));
    const witnesses = [];
    for (const left of serviceByNode.get(transfer.fromNode) ?? []) {
      for (const right of serviceByNode.get(transfer.toNode) ?? []) {
        const origin = nodeById.get(left.to).station;
        const destination = nodeById.get(right.to).station;
        if (origin === destination || origin === stationId || destination === stationId) continue;
        const demonstratedEdges = [left.edge, { ...transfer, kind: "TRANSFER", zones: [], attributes: [] }, right.edge];
        const demonstratedWeight = demonstratedEdges.reduce((total, edge) => total + edge.weight, 0);
        const noReaderPath = shortestPath(edges, left.to, right.to, excludedTransfers);
        if (noReaderPath == null || demonstratedWeight >= noReaderPath.weight) continue;
        const demonstratedPricing = pathPricing(demonstratedEdges);
        const noReaderPricing = pathPricing(noReaderPath.edges);
        const comparisons = ["PEAK", "OFF_PEAK"].map(peakStatus => ({
          demonstrated: demonstratedPricing.adultAmountPence[peakStatus],
          noReader: noReaderPricing.adultAmountPence[peakStatus]
        }));
        if (comparisons.some(row => row.demonstrated == null || row.noReader == null)
            || comparisons.some(row => row.demonstrated > row.noReader)
            || !comparisons.some(row => row.demonstrated < row.noReader)) {
          continue;
        }
        witnesses.push({
          origin,
          originName: stationById.get(origin).name,
          destination,
          destinationName: stationById.get(destination).name,
          demonstratedPath: {
            weight: demonstratedWeight,
            edgeIds: demonstratedEdges.map(edge => edge.id),
            ...demonstratedPricing
          },
          noReaderPath: {
            weight: noReaderPath.weight,
            edgeIds: noReaderPath.edges.map(edge => edge.id),
            ...noReaderPricing
          }
        });
      }
    }
    witnesses.sort((left, right) => {
      const leftSaving = ["PEAK", "OFF_PEAK"].reduce((total, peak) => total
        + left.noReaderPath.adultAmountPence[peak] - left.demonstratedPath.adultAmountPence[peak], 0);
      const rightSaving = ["PEAK", "OFF_PEAK"].reduce((total, peak) => total
        + right.noReaderPath.adultAmountPence[peak] - right.demonstratedPath.adultAmountPence[peak], 0);
      return rightSaving - leftSaving || left.origin.localeCompare(right.origin)
        || left.destination.localeCompare(right.destination);
    });
    if (witnesses.length > 0) {
      recommendations.push({
        station: stationId,
        stationName: stationById.get(stationId).name,
        transferEdge: transfer.id,
        betweenServiceGroups: [
          serviceByNode.get(transfer.fromNode)?.[0]?.edge.serviceGroup,
          serviceByNode.get(transfer.toNode)?.[0]?.edge.serviceGroup
        ],
        witness: witnesses[0]
      });
    }
  }
  return recommendations.sort((left, right) => left.station.localeCompare(right.station)
    || left.transferEdge.localeCompare(right.transferEdge));
}

function mandatoryOsiHigherFareFindings() {
  const edges = graphEdges();
  const serviceByNode = new Map();
  for (const edge of edges.filter(edge => edge.kind === "SERVICE")) {
    serviceByNode.set(edge.fromNode, [...serviceByNode.get(edge.fromNode) ?? [], { edge, to: edge.toNode }]);
    if (!edge.directional) {
      serviceByNode.set(edge.toNode, [...serviceByNode.get(edge.toNode) ?? [], { edge, to: edge.fromNode }]);
    }
  }
  const findingsByKey = new Map();
  for (const osi of osiLinks.filter(link => link.routeDemonstrationEligible)) {
    for (const sourceNode of nodesByStation.get(osi.fromStation) ?? []) {
      for (const targetNode of nodesByStation.get(osi.toStation) ?? []) {
        for (const left of serviceByNode.get(sourceNode.id) ?? []) {
          for (const right of serviceByNode.get(targetNode.id) ?? []) {
            const origin = nodeById.get(left.to).station;
            const destination = nodeById.get(right.to).station;
            if (origin === destination) continue;
            const osiEdge = { id: osi.id, weight: osi.weight, zones: [], attributes: [], kind: "OSI" };
            const alternativeEdges = [left.edge, osiEdge, right.edge];
            const defaultPath = shortestStationPath(edges, origin, destination);
            if (defaultPath == null) continue;
            const alternativeWeight = alternativeEdges.reduce((total, edge) => total + edge.weight, 0);
            if (alternativeWeight > Math.ceil(defaultPath.weight
                * snapshot.transportNetwork.routeGenerationPolicy.maxWeightRatioToDefault)) {
              continue;
            }
            const alternativePricing = pathFareTable(alternativeEdges);
            const defaultPricing = pathFareTable(defaultPath.edges);
            const higherFares = alternativePricing.fares.flatMap(alternativeFare => {
              const defaultFare = defaultPricing.fares.find(fare => fare.discount === alternativeFare.discount
                && fare.peakStatus === alternativeFare.peakStatus);
              if (defaultFare == null || alternativeFare.amountPence <= defaultFare.amountPence) return [];
              return [{
                discount: alternativeFare.discount,
                peakStatus: alternativeFare.peakStatus,
                alternativeAmountPence: alternativeFare.amountPence,
                defaultAmountPence: defaultFare.amountPence
              }];
            });
            if (higherFares.length === 0) continue;
            const finding = {
              osiLink: osi.id,
              fromStation: osi.fromStation,
              toStation: osi.toStation,
              origin,
              originName: stationById.get(origin).name,
              destination,
              destinationName: stationById.get(destination).name,
              alternativePath: {
                weight: alternativeWeight,
                edgeIds: alternativeEdges.map(edge => edge.id),
                ...alternativePricing
              },
              defaultPath: {
                weight: defaultPath.weight,
                edgeIds: defaultPath.edges.map(edge => edge.id),
                ...defaultPricing
              },
              higherFares
            };
            const key = [osi.id, origin, destination, alternativePricing.fareScale,
              alternativePricing.zones, defaultPricing.fareScale, defaultPricing.zones].join("|");
            const existing = findingsByKey.get(key);
            if (existing == null || finding.alternativePath.weight < existing.alternativePath.weight) {
              findingsByKey.set(key, finding);
            }
          }
        }
      }
    }
  }
  return [...findingsByKey.values()].sort((left, right) => left.osiLink.localeCompare(right.osiLink)
    || left.origin.localeCompare(right.origin) || left.destination.localeCompare(right.destination));
}

const pinkRecommendations = pinkReaderFindings();
const pinkInstallationChoices = new Map([
  ["transfer-ICC-1-2", "Sea View line/TfN Rail transfer at a source-authored zones 2/3 station."],
  ["transfer-MYW-1-2", "Ocean line/TfN Rail transfer at a source-authored zone 2 station."],
  ["transfer-NWE-1-4", "Metropolitan line/TfN Rail transfer at a source-authored zone 2 station whose witness avoiding route enters zone 1."],
  ["transfer-SWJ-1-3", "Metropolitan line/TfN Rail transfer at a source-authored zones 2/3 station."]
]);
const pinkInstallationShortlist = pinkRecommendations
  .filter(recommendation => pinkInstallationChoices.has(recommendation.transferEdge))
  .map(recommendation => {
    const witness = recommendation.witness;
    const savings = ["PEAK", "OFF_PEAK"].map(peakStatus => witness.noReaderPath.adultAmountPence[peakStatus]
      - witness.demonstratedPath.adultAmountPence[peakStatus]);
    return {
      station: recommendation.station,
      stationName: recommendation.stationName,
      demonstratesStation: recommendation.station,
      transferEdge: recommendation.transferEdge,
      betweenServiceGroups: recommendation.betweenServiceGroups,
      reasoning: `${pinkInstallationChoices.get(recommendation.transferEdge)} `
        + `${witness.originName} to ${witness.destinationName} has weight ${witness.demonstratedPath.weight} `
        + `through the transfer instead of ${witness.noReaderPath.weight} when avoiding it, saving `
        + `${savings[0]}p peak and ${savings[1]}p off-peak.`,
      witness
    };
  });
const shortlistedTransferEdges = new Set(pinkInstallationShortlist.map(reader => reader.transferEdge));
const shortlistAvoidingPathConflicts = pinkInstallationShortlist.flatMap(reader => reader.witness.noReaderPath.edgeIds
  .filter(edgeId => shortlistedTransferEdges.has(edgeId))
  .map(edgeId => ({ reader: reader.transferEdge, avoidingPathUsesReader: edgeId })));
const zoneOneShortlist = pinkInstallationShortlist
  .filter(reader => stationZones(stationById.get(reader.station).zone).includes(1))
  .map(reader => reader.station);
if (pinkInstallationShortlist.length !== pinkInstallationChoices.size
    || shortlistAvoidingPathConflicts.length > 0 || zoneOneShortlist.length > 0) {
  throw new Error(`Pink-reader installation shortlist is incomplete or internally conflicting: `
    + `selected=${pinkInstallationShortlist.map(reader => reader.transferEdge)}, `
    + `conflicts=${JSON.stringify(shortlistAvoidingPathConflicts)}, zone1=${zoneOneShortlist}.`);
}
const configuredPinkReaders = pinkInstallationShortlist.map(reader => ({
  id: `pink-${reader.station}`,
  station: reader.station,
  demonstratesStation: reader.demonstratesStation,
  onTransferEdges: [reader.transferEdge],
  inService: true
}));
snapshot.transportNetwork.pinkReaders = configuredPinkReaders;
const mandatoryOsiFindings = mandatoryOsiHigherFareFindings();
const mandatoryOsiLinksWithHigherFares = [...new Set(mandatoryOsiFindings.map(finding => finding.osiLink))].sort();
const networkReport = {
  schemaVersion: 1,
  generatedStationMethod: {
    eligibility: "MTR train station without a direct normalized-name match or reviewed v1 station-code alias, on at least one route containing an existing v1 farewise station.",
    zoneAssignment: "Median route observation within each service group, then median across service groups, rounded to the nearest whole or dual zone and clamped to zones 1-9. Each route observation is interpolated between its nearest existing farewise stations.",
    fareScaleAssignment: "Each route observation applies the v1 absorption and common-fallback rules to its nearest existing farewise-station anchors. Observations are combined within and then across service groups using the same rules. Each service edge applies those rules to its two adjacent farewise stations; route attribute sets are resolved by exact-set rules generated from the resulting edge scales.",
    stationCodeAssignment: "Retain a supplied v1 code through direct name matching or the reviewed alias table. Assign a new mnemonic code only where neither exists."
  },
  retainedV1StationAliases,
  generatedStations: generatedStationAssignments,
  splitFarewiseStations,
  pinkReaderAnalysis: {
    configuredReaders: configuredPinkReaders.length,
    rationale: "The source has no configured pink readers. The developer approved the four audited, wholly non-zone-1 installation candidates after reviewing their route and adult fare witnesses.",
    candidateMethod: "A candidate is an internal service-group transfer for which a shorter demonstrated witness journey is cheaper than a path avoiding every internal transfer at that station in both adult peak and off-peak example tables.",
    installationRule: "Do not install pink readers at a station whose fare zone set includes zone 1.",
    installedReaders: configuredPinkReaders,
    installationShortlist: pinkInstallationShortlist,
    shortlistAvoidingPathConflicts,
    recommendations: pinkRecommendations
  },
  mandatoryOsiHigherFareAnalysis: {
    modellingAssumption: "The eight planned H-platform links are explicitly mandatory because the H and non-H platform groups are separate farewise stations with no internal transfer. The audit treats each other migrated routeDemonstrationEligible OSI as mandatory route evidence because v1 supplies no separate mandatory/optional flag; an administrator must change eligibility if a no-touch interchange is available.",
    auditedLinks: osiLinks.filter(link => link.routeDemonstrationEligible).length,
    linksWithHigherFares: mandatoryOsiLinksWithHigherFares,
    findingCount: mandatoryOsiFindings.length,
    findings: mandatoryOsiFindings
  }
};

const bundle = {
  schemaVersion: 1,
  fareDataSnapshots: [snapshot]
};

await writeFile(outputFile, `${JSON.stringify(bundle, null, 2)}\n`, "utf8");
await writeFile(reportFile, `${JSON.stringify(networkReport, null, 2)}\n`, "utf8");
console.log(
  `Migrated ${snapshot.fareTable.length} fare rows, ${snapshot.capLevels.length} cap rows, `
    + `${stations.length} stations, ${serviceEdges.length} MTR edges, ${transferEdges.length} transfers, `
    + `and ${osiLinks.length} OSIs to ${basename(outputFile)}; wrote ${pinkRecommendations.length} `
    + `pink-reader findings to ${basename(reportFile)}.`
);
