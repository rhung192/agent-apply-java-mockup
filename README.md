# Job Search / Resume Multi-Agent System

A multi-agent system written in plain Java (no external libraries) that helps a job seeker find jobs, rank them against their profile, and get resume improvement suggestions from an LLM.

Three agents run as separate programs and talk to one **central server** over sockets:

```
                        +----------------------+
  JSearch API  <------> | Job Scouting Agent   |--+
 (external jobs)        +----------------------+  |
                                                  |   update_job_listings
                        +----------------------+  |   get_user_profile
                        | Job Matching Agent   |--+-->  +-----------------+
                        +----------------------+  |    |  CentralServer  |
                                                  |    |  (port 8080)    |
  Gemini API  <-------> +----------------------+  |    |  - UserProfile  |
 (LLM)                  | Resume Agent         |--+    |  - List<Job>    |
                        |  (console, human in  |       +-----------------+
                        |   the loop)          |
                        +----------------------+
```

## The pieces

### Agents (clients)

| Agent | Percepts | Actions | Environment |
|---|---|---|---|
| **JobScoutingAgent** | User profile from the server | Searches JSearch, sends new jobs to the server | JSearch API + server |
| **JobMatchingAgent** | Server "version" number (did anything change?), profile + jobs | Scores every job against the profile, sorts best-first, sends the sorted list back | Server |
| **ResumeAgent** | Menu choices and typed input, job list and profile from the server, LLM reply | Updates the profile on the server, shows jobs/profile, asks the LLM for resume suggestions | Server, user, LLM |

### Other components

| Class | Purpose |
|---|---|
| `CentralServer` | `ServerSocket` on port 8080. Holds the shared `UserProfile` and `List<Job>`. One thread per connection. |
| `UserProfile` | Data object: name, email, summary, education, preferred location, remote-only flag, desired titles, skills, experience. |
| `Job` | Data object for one JSearch posting (id, title, employer, location, remote, type, description, apply link, qualifications) plus a `matchScore`. |
| `ServerClient` | Helper every agent uses to send one action to the server and read the reply. |
| `MiniJson` | Tiny JSON parser (Java has no built-in one), used for the JSearch and Gemini responses. |
| `GeminiClient` | The LLM component: sends a prompt to the Gemini API and returns the text. Falls back to other models if one is busy. |
| `SeedProfile` | Optional test helper: pushes a hard-coded profile to the server (the Resume Agent's option 1 does the same job). |

## Requirements

- **Java 11 or newer** (uses `java.net.http.HttpClient`). Check with `java -version` and `javac -version`.
- A **JSearch API key** (OpenWeb Ninja), used by the Job Scouting Agent.
- A **Gemini API key** from Google AI Studio, used by the Resume Agent. The Gemini API has a free tier.

No other libraries or build tools are needed.

## Setup

### 1. Put all `.java` files in one folder

```
CentralServer.java    GeminiClient.java       Job.java
JobMatchingAgent.java JobScoutingAgent.java   MiniJson.java
ResumeAgent.java      SeedProfile.java        ServerClient.java
UserProfile.java
```

### 2. Set your API keys

The keys are read from environment variables so they never live in the source code. Set them in each terminal where you run the agent that needs them (`JSEARCH_API_KEY` for the Job Scouting Agent, `GEMINI_API_KEY` for the Resume Agent).

**Mac / Linux:**
```bash
export JSEARCH_API_KEY="your_jsearch_key"
export GEMINI_API_KEY="your_gemini_key"
```

**Windows PowerShell:**
```powershell
$env:JSEARCH_API_KEY="your_jsearch_key"
$env:GEMINI_API_KEY="your_gemini_key"
```

These last only for the current terminal window. (Quick alternative: replace `System.getenv("...")` with your key in quotes in `JobScoutingAgent.java` / `GeminiClient.java`. Don't share or publish code with a key in it.)

### 3. Compile

```bash
javac *.java
```

## Running the system

Open a separate terminal for each step, all in the same folder.

| Step | Command | Notes |
|---|---|---|
| 1 | `java CentralServer` | Must start first. Leave it running. |
| 2 | `java JobMatchingAgent` | Leave it running. It checks the server every 5 seconds and re-ranks jobs whenever something changes. |
| 3 | `java ResumeAgent` | Choose **option 1** to enter your profile. |
| 4 | `java JobScoutingAgent` | Run it manually whenever you want fresh jobs. Needs `JSEARCH_API_KEY`. |
| 5 | Back in `ResumeAgent` | **Option 2** shows the ranked jobs; **option 3** gets resume suggestions. |

After step 4 finishes, the Matching Agent prints "Change detected" and its top 5 matches within a few seconds.

### Resume Agent menu

```
1. Upload resume (enter your profile)
2. View current job list
3. Get resume suggestions from Gemini
4. View my current profile (from server)
5. Quit
```

1. **Upload resume** asks for your details one question at a time (comma-separated lists for titles and skills; one line per experience entry, blank line to finish) and replaces the profile stored on the server.
2. **View current job list** shows each job's match score, title, employer, location, remote/on-site, type, posted date and apply link.
3. **Get resume suggestions** sends your profile to Gemini and prints 5 to 8 suggestions.
4. **View my current profile** prints the profile stored on the server.
5. **Quit** exits cleanly.

> **Privacy note:** option 3 sends your profile to the Gemini API. Google's docs say prompts are only excluded from product improvement on the paid tier, so consider leaving your email and phone out while testing on the free tier.

## How the agents communicate

Every request is one short connection: the agent sends an action name, then a payload if needed, the server replies and closes the connection. Objects are sent with Java serialization, so every program must be compiled from the same `Job` and `UserProfile` classes.

| Action | Used by | Payload | Reply |
|---|---|---|---|
| `update_user_profile` | Resume Agent | `UserProfile` | `"OK"` |
| `get_user_profile` | Scouting, Resume | none | `UserProfile` |
| `update_job_listings` | Scouting | `List<Job>` | `"OK"` (duplicates by `jobId` are skipped) |
| `get_job_listings` | Resume, Scouting | none | `List<Job>` in current sorted order |
| `match_context` | Matching | none | `UserProfile`, then `List<Job>` |
| `update_matched_jobs` | Matching | sorted `List<Job>` | `"OK"` (replaces the list) |
| `get_version` | Matching | none | `Integer`, which increases when the profile or job list changes (re-sorting does not change it) |

## How jobs are scored

The Matching Agent gives each job a score from 0 to 100 using three measures. Weights are constants at the top of `JobMatchingAgent.java`.

| Measure | Weight | How |
|---|---|---|
| Skills | 50% | Share of your skills found as whole words in the job's title, description and qualifications |
| Title | 30% | Best word overlap between your desired titles and the job title |
| Location | 20% | Remote-only: 1 if the job is remote. Otherwise 1 if the job's city appears in your preferred location |

## Configuration

| What | Where |
|---|---|
| Server port | `CentralServer.PORT` (8080) |
| Search window, country, default query | `JobScoutingAgent` constants (`DATE_POSTED`, `COUNTRY`, `DEFAULT_QUERY`) |
| Matching weights and polling interval | `JobMatchingAgent` constants |
| Gemini model fallback list | `GeminiClient.MODELS` |

The Scouting Agent builds one JSearch query per desired job title and uses one page per query, so each query is one API request. JSearch plans have a monthly request limit, so keep the title list short.

## Troubleshooting

| Problem | Likely cause / fix |
|---|---|
| `Connection refused` | `CentralServer` isn't running. Start it first. |
| `javac` not found | Install a JDK (Java 11+) and make sure it's on your PATH. |
| JSearch returns HTTP 401/403 | Missing or wrong `JSEARCH_API_KEY` in that terminal. |
| Scouting finds jobs but the matcher shows all 0 scores | Profile is empty. Use Resume Agent option 1 first. |
| Gemini HTTP 503 ("high demand") | The agent automatically tries the next model in `MODELS`. If all fail, wait a minute and retry. |
| Gemini HTTP 429 | Free-tier rate limit reached. Wait, or switch models in `MODELS`. |
| Gemini HTTP 404 | A model name is wrong or retired. Update `MODELS` using the list in Google AI Studio. |
| Gemini HTTP 400/403 | Bad or missing `GEMINI_API_KEY`. |
| Everything disappeared | The server keeps data in memory only. Restarting `CentralServer` clears the profile and jobs. |

## Limitations

- Data is stored in memory only (no database).
- Plain keyword matching, not semantic similarity.
- If the Scouting Agent adds jobs at the exact moment the Matching Agent is saving its sorted list, those jobs can be overwritten. The next scout run restores them.
- Minimal error handling by design; the agents are meant to be run by hand and watched.

## Ideas for next steps

- Pass the top-ranked job's description into the Resume Agent's prompt so Gemini tailors suggestions to one posting.
- Let the Scouting Agent run on a timer instead of by hand.
- Save the profile and jobs to a file so they survive a server restart.
