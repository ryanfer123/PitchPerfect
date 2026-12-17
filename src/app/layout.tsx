import "./globals.css";
export const metadata = {
  title: "PitchPerfect · Speaking studio",
  description:
    "Rehearse an interview, pitch or viva with Pip. Speak, reshape your answer and face a follow-up.",
};
export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html lang="en-IN">
      <body>{children}</body>
    </html>
  );
}
