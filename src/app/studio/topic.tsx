import { useState } from "react";
import { ArrowRight, PencilLine } from "lucide-react";
import { topicSchema, type PanelMode } from "./panel";
import styles from "./topic.module.css";

const choices = {
  Interview: {
    heading: "What are you interviewing for?",
    placeholder: "Role, skill or industry",
    examples: ["Software engineering", "Marketing", "Data analysis"],
  },
  Viva: {
    heading: "What’s your viva about?",
    placeholder: "Project, subject or experiment",
    examples: ["Study groups", "Solar energy", "Databases"],
  },
  Pitch: {
    heading: "What are you pitching?",
    placeholder: "Describe your idea in a few words",
    examples: ["Food waste", "Campus transport", "Peer tutoring"],
  },
};

export function TopicSetup({
  mode,
  initial,
  generate,
  custom,
  error,
}: {
  mode: PanelMode;
  initial: string;
  generate: (topic: string) => void;
  custom: () => void;
  error: boolean;
}) {
  const [draft, setDraft] = useState(initial);
  const { heading, placeholder, examples } = choices[mode];
  const parsed = topicSchema.safeParse(draft);
  return (
    <form
      className={styles.setup}
      onSubmit={(e) => {
        e.preventDefault();
        if (parsed.success) generate(parsed.data);
      }}
    >
      <h1>
        <label htmlFor="practice-topic">{heading}</label>
      </h1>
      <input
        id="practice-topic"
        aria-label="Practice topic"
        aria-describedby="topic-privacy"
        autoComplete="off"
        maxLength={100}
        placeholder={placeholder}
        value={draft}
        onChange={(e) => setDraft(e.target.value)}
      />
      {draft.length > 1 && !parsed.success && (
        <p role="status">Use a short topic without links or contact details.</p>
      )}
      <div className={styles.suggestions}>
        {examples.map((choice) => (
          <button
            type="button"
            key={choice}
            aria-pressed={draft === choice}
            onClick={() => setDraft(choice)}
          >
            {choice}
          </button>
        ))}
      </div>
      {error && (
        <p role="status">
          Pip couldn’t prepare a question on this topic. Try again or write your
          own.
        </p>
      )}
      <div className={styles.buttons}>
        <button className="primary" disabled={!parsed.success}>
          Generate question <ArrowRight />
        </button>
        <button type="button" onClick={custom}>
          <PencilLine /> Custom question
        </button>
      </div>
    </form>
  );
}
