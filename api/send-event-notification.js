import { forwardToWorker } from "./_bridge.js";

export const config = { api: { bodyParser: false } };

export default async function handler(req, res) {
  return forwardToWorker(req, res, "/send-event-notification");
}
