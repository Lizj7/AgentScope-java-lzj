import * as utils from "./utils.js";
export async function* events(res, signal) {
  // TODO: throw error?
  if (!res.body) return;
  let iter = utils.stream(res.body);
  let line,
    reader = iter.getReader();
  let event;
  for (;;) {
    if (signal && signal.aborted) {
      return reader.cancel();
    }
    line = await reader.read();
    if (line.done) return;
    if (!line.value) {
      if (event) yield event;
      event = undefined;
      continue;
    }
    let [field, value] = utils.split(line.value) || [];
    if (!field) continue; // comment or invalid
    if (field === "data") {
      event ||= {};
      event[field] = event[field] ? event[field] + "\n" + value : value;
    } else if (field === "event") {
      event ||= {};
      event[field] = value;
    } else if (field === "id") {
      event ||= {};
      event[field] = +value || value;
    } else if (field === "retry") {
      event ||= {};
      event[field] = +value || undefined;
    }
  }
}

export async function stream(input, init) {
  let req = new Request(input, init);
  utils.fallback(req.headers, "Accept", "text/event-stream");
  utils.fallback(req.headers, "Content-Type", "application/json");
  let r = await fetch(req);
  if (!r.ok) throw r;
  return events(r, req.signal);
}
