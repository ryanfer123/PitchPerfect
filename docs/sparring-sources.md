# How the panels choose a question

With Gemma installed, the [question generator](../android/app/src/main/java/com/honeypotato/pitchperfect/InterviewGeneration.kt) asks the model to create an opening from your chosen subject and panel role. Guided mode has twelve starting scenarios per panel. The examples are original practice questions informed by the sources below. The sources describe typical interview themes and assessment criteria. They do not establish a frequency ranking.

| Panel | What the speaker practises | Reference |
| --- | --- | --- |
| Placement officer | Introduce yourself through an example, connect your CV to the role, show your part in a team decision and explain the result. | [Sri Venkateswara College, University of Delhi, placement process](https://www.svc.ac.in/public/index.php/placements) and [VIT Chennai, preparing for placements](https://chennai.vit.ac.in/how-to-prepare-for-college-placements/) |
| Viva examiner | Justify a method, explain what is original, describe the limits of the evidence and help someone repeat the experiment. The app adapts research viva themes to campus projects. | [University of Edinburgh, viva preparation and example questions](https://www.docs.hss.ed.ac.uk/iad/Postgraduate/PhD_researchers/Viva_Preparation1-11.pdf#page=9) |
| Hackathon judge | Show a working example, distinguish the idea from existing options and explain the costs and impact of a larger pilot. | [Smart India Hackathon, idea selection criteria](https://sih.gov.in/letters/Guidelines-College-SPOC.pdf#page=20) |
| College client | Ask about the current process, identify who will approve spending, agree on a delivery date and define what a trial must prove. | [Salesforce, discovery calls](https://www.salesforce.com/blog/sales/what-is-a-discovery-call/) and [Trailhead, qualifying a buyer](https://trailhead.salesforce.com/content/learn/modules/build-a-sales-process/learn-about-the-sales-process) |
| Debate rival | Defend a position on classroom technology, remote work or social media. Respond to objections and offer a workable compromise. | [Government Engineering College, Modasa, group discussion topics](https://tnp.gecmodasa.ac.in/assets/data/records/Group_Discussion.pdf#page=3) and [VIT Chennai, group discussion preparation](https://chennai.vit.ac.in/how-to-prepare-for-college-placements/) |

## Try the same opening three ways

Choose Placement officer and enter the same custom opening each time. “Your placement cell has to move 80 interviews to a new hall. What do you do first?” In English, try these answers on separate attempts. The local follow-up can take a different direction each time.

| What you say | What the placement officer can ask about |
| --- | --- |
| “I’ll post the change in our WhatsApp group.” | Checking whether candidates saw the update |
| “I’ll reschedule candidates in batches.” | Avoiding overlapping slots |
| “I’ll put volunteers at the old entrance.” | Redirecting late arrivals |

A reply about acknowledgements can shift the question to candidates who never respond. A short reply with no new detail can use the previous answer. Live interviews check generated questions against recent ones. If a new question fails validation twice, you can retry or choose guided prompts. The pressure setting and delivery cues can change the difficulty. Without a transcript the panel has no evidence of what you said.

See [the starting scenarios](../android/app/src/main/java/com/honeypotato/pitchperfect/PanelCases.kt), [role-specific actions](../android/app/src/main/java/com/honeypotato/pitchperfect/PanelDetails.kt) and [the tests](../android/app/src/test/java/com/honeypotato/pitchperfect/PanelDetailsTest.kt).
