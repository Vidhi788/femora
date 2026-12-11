import { apiFetch, API_BASE } from "./http.js";

async function readResponse(response) {
  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    throw new Error(
      data.message || "Could not complete wellness request."
    );
  }

  return data;
}

// Get today's wellness data
export async function getTodayWellness() {
  const response = await apiFetch(
    `${API_BASE}/api/checkins/today`
  );

  return readResponse(response);
}

// Save hydration, sleep or mood
export async function saveWellness(values) {
  const response = await apiFetch(
    `${API_BASE}/api/checkins`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify(values),
    }
  );

  await readResponse(response);

  return getTodayWellness();
}

// Get seven-day wellness history
export async function getWellnessHistory() {
  const response = await apiFetch(
    `${API_BASE}/api/checkins/history`
  );

  return readResponse(response);
}

// Get personalized wellness insights
export async function getWellnessInsights() {
  const response = await apiFetch(
    `${API_BASE}/api/wellness/insights`
  );

  return readResponse(response);
}