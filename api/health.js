import { forwardToWorker } from "./_bridge.js";

export default async function handler(req, res) {
  return forwardToWorker(req, res, "/health");
}
