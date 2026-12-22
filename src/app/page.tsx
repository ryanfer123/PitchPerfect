import {
  AudioLines,
  ArrowUpRight,
  ArrowRight,
  Mic,
  Video,
  Languages,
  ChartNoAxesCombined,
  Download,
  Plus,
} from "lucide-react";
import Image from "next/image";
import { Preview, Film } from "./preview";
import "./product.css";
const androidRelease = "https://github.com/ryanfer123/PitchPerfect/releases/tag/android-v1.2.0";
const androidApk = "https://github.com/ryanfer123/PitchPerfect/releases/download/android-v1.2.0/pitchperfect-android-1.2.0.apk";

export const metadata = {
  title: "PitchPerfect · Practise for the real thing",
  description:
    "Meet Pip, a speaking coach for placement interviews, project vivas and pitches. Explore Android tools or start in the OpenUI web studio.",
};
const kit = [
  [
    Mic,
    "Practise out loud",
    "Practise a line, a full answer or a keyword challenge. Review the words, pauses and pace that shaped your take.",
  ],
  [
    Video,
    "Rehearse on camera",
    "Live mode uses the front camera and available phone sensors. Pip can suggest better light or framing while you speak.",
  ],
  [
    Languages,
    "Choose your language",
    "Use the app in English, Hindi, Marathi or Tamil. English and Hindi speech models come with the app. Other voice options depend on your phone.",
  ],
  [
    ChartNoAxesCombined,
    "Pick up where you left off",
    "Track drills, set a weekly goal and revisit reviews. Sign in on Android to sync supported settings, completed drills, streaks and XP.",
  ],
] as const;
const faq = [
  [
    "What can I try right now?",
    "The web studio is free to try without an account. Record in English or type your answer. Pick a time limit, listen to a question, or write your own. On Android, you can practise as a guest or sign in with email and password to keep your progress.",
  ],
  [
    "What comes back when I reinstall the app?",
    "Check Account for a successful sync before uninstalling. Sign in with the same email and password to restore your profile, completed drills, goals, settings, streak and XP. Reviews and Pip’s coaching history stay on the phone. This release installs separately from older guest previews, so keep the old app if you need its history.",
  ],
  [
    "How does Pip pick a follow-up?",
    "Pip looks at wording and recent questions. An interviewer might ask what you personally did after a team answer. A viva examiner might ask how you tested an idea. Pace and pauses can guide the next exercise, but they don’t measure confidence.",
  ],
  [
    "What happens to my recording?",
    "In the studio, browser dictation may use your browser’s speech service. You can check the transcript before coaching. The studio sends your text, question context and practice cues to the server and OpenUI. Audio stays out of that request. History stores summaries in this browser and you can clear them.",
  ],
  [
    "Which parts work on the phone?",
    "Android processes practice audio and camera frames on the device. On first launch, choose a goal, try a spoken line and prepare the speech model. The optional Gemma 4 E2B download (2.34 GB) adds local coaching on compatible phones. You can skip it and use guided drills. Account sync and downloads need a connection.",
  ],
  [
    "What else is in Training?",
    "In Sparring, pick a panel and tell Pip about your project, idea or target role. Choose 1, 2, 3 or 5 minutes of speaking time and set the pressure. Pip’s questions don’t use up your time. Gemma writes the questions on your phone. Answer aloud in English and the panel follows up on what you say. You can also rehearse a script, tell a story around three keywords or practise one sentence in short beats. Talk to Pip gives you a technique and links to a relevant drill.",
  ],
];
export default function Product() {
  return (
    <div className="product" id="home">
      <a className="skip" href="#about">
        Skip to product
      </a>
      <nav className="productNav bounds" aria-label="Main">
        <a href="#home" className="logo">
          <AudioLines />
          PitchPerfect
        </a>
        <div className="jump">
          <a href="#studio">Web studio</a>
          <a href="#android">Android download</a>
          <a href="#faq">FAQ</a>
        </div>
        <a className="go" href="/studio">
          Start practising <ArrowUpRight />
        </a>
      </nav>
      <main id="about">
        <section className="hello bounds">
          <div className="lead">
            <h1>
              Practise for
              <br />
              the <em>real thing.</em>
            </h1>
            <p>
              Meet Pip, your speaking coach for placement interviews, project
              vivas and pitches. Pick your topic, answer aloud and practise
              the follow-up.
            </p>
            <div className="launch">
              <a className="go sun" href="/studio">
                <Mic />
                Try the web studio
              </a>
              <a className="go" href={androidApk}>
                <Download aria-hidden="true" /> Download Android APK
              </a>
            </div>
          </div>
          <Preview />
        </section>
        <section className="showcase" id="studio">
          <div className="bounds pair">
            <div className="workImage">
              <Image
                src="/screens/edit.webp"
                loading="eager"
                width={1320}
                height={880}
                alt="A real OpenUI exercise offering to cut ‘um, basically’ from a canteen interview answer."
              />
            </div>
            <div>
              <strong className="kicker">Web studio · Powered by OpenUI</strong>
              <h2>
                Put your words
                <br />
                <em>to work.</em>
              </h2>
              <p>
                “Um, basically…” can bury your best point. Tap the phrases you
                want to cut and watch your answer change.
              </p>
              <p>
                Give Pip a different answer and the exercise changes too.
                Rearrange your story, add a missing detail or practise one
                breath at a time.
              </p>
              <a className="more" href="/studio">
                Practise an answer <ArrowRight />
              </a>
            </div>
          </div>
        </section>
        <section className="bounds tools" id="android">
          <strong className="kicker">Inside the Android app</strong>
          <h2>
            A coach in <em>your corner.</em>
          </h2>
          <div className="androidDownload">
            <a className="go sun" href={androidApk}>
              <Download aria-hidden="true" /> Download Android APK
            </a>
            <p>Version 1.2.0 · Android 8+ · arm64 or x86_64 · ~200 MiB.</p>
            <p>Sign in to save your drills, goals, streak and XP.</p>
            <a className="more" href={androidRelease}>
              Release notes and checksum <ArrowUpRight aria-hidden="true" />
            </a>
          </div>
          <div className="featureList">
            {kit.map(([Icon, title, copy]) => (
              <article key={title}>
                <Icon />
                <div>
                  <h3>{title}</h3>
                  <p>{copy}</p>
                </div>
              </article>
            ))}
          </div>
          <div className="training">
            <div>
              <h2>
                Rushing your words?
                <br />
                <em>Talk to Pip.</em>
              </h2>
              <p>
                Tell Pip “I rush” for a breathing cue and a short pacing drill.
                Then try Sparring. A placement officer asks a question aloud,
                listens to your answer and follows up on what you said. Switch
                on the front camera for framing and posture tips.
              </p>
            </div>
            <div className="duo">
              {["tip", "panel"].map((a) => (
                <Image
                  loading="eager"
                  width={400}
                  height={822}
                  key={a}
                  src={"/screens/" + a + ".webp"}
                  alt={
                    a === "tip"
                      ? "Pip recommending Speak in beats"
                      : "Sparring with the viva examiner"
                  }
                />
              ))}
            </div>
          </div>
        </section>
        <section className="bounds demoSection" id="demo" aria-labelledby="demo-title">
          <div>
            <strong className="kicker">Product demo</strong>
            <h2 id="demo-title">See PitchPerfect <em>in action.</em></h2>
            <a className="androidFilm" href="/pitchperfect-live.mp4">Watch the Android walkthrough · 58 sec</a>
          </div>
          <Film />
        </section>
        <section className="bounds answers" id="faq">
          <h2>
            Good to <em>know.</em>
          </h2>
          <div>
            {faq.map(([q, a]) => (
              <details key={q}>
                <summary>
                  {q}
                  <Plus />
                </summary>
                <p>{a}</p>
              </details>
            ))}
          </div>
        </section>
      </main>
      <footer>
        <div className="bounds">
          <b>PitchPerfect</b>
          <a href="https://github.com/ryanfer123/PitchPerfect">GitHub</a>
          <a href="/studio">Open studio ↗</a>
        </div>
      </footer>
    </div>
  );
}
