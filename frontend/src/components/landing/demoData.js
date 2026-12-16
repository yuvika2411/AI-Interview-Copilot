export const HERO_SCRIPT = [
  {
    who: 'AI interviewer',
    text: 'How would you stop one user from requesting 50 OTPs in a minute?',
    isAi: true,
  },
  {
    who: 'Candidate',
    text: "I'd rate limit it in Redis, with a counter per user that expires after sixty seconds.",
    isAi: false,
  },
  {
    who: 'AI follow-up',
    text: 'You said a counter. What happens if two requests read it at the same moment?',
    isAi: true,
  },
  {
    who: 'Candidate',
    text: "They could both pass. I'd use an atomic INCR so the check and update happen together.",
    isAi: false,
  },
]

export const DEMO_STAGE_NAMES = ['Project', 'Question', 'Answer', 'Follow-up', 'Feedback']

export const DEMO_STAGE_ICONS = ['file-text', 'bot', 'user-round', 'git-branch']

export const DEMO_PROJECTS = [
  {
    name: 'OTP authentication',
    icon: 'lock-keyhole',
    stages: [
      'Developed an OTP-based authentication system using Spring Boot and Redis.',
      'How would you stop the same user from generating many OTPs in a short time?',
      'I would implement rate limiting using Redis.',
      'How would you make sure two simultaneous requests don’t bypass your rate limit?',
    ],
    better:
      'I’d keep a per-user counter in Redis and increment it atomically, set an expiry on the first request, and reject with 429 and a retry time once the limit is hit.',
  },
  {
    name: 'E-commerce API',
    icon: 'shopping-bag',
    stages: [
      'Built REST APIs for orders and inventory management.',
      'Two customers buy the last item at the same time. What does your API do?',
      'I would check the stock before creating the order.',
      'What if both requests pass the stock check before either one writes?',
    ],
    better:
      'I’d make the check and the decrement one conditional update, so only one request can take the last unit. The other gets a 409 and a clear out-of-stock message.',
  },
  {
    name: 'Real-time chat',
    icon: 'messages-square',
    stages: [
      'Created a real-time chat app using WebSockets.',
      'Why did you choose WebSockets over polling?',
      'A WebSocket keeps the connection open, so messages arrive instantly.',
      'How does a user get messages that were sent while they were offline?',
    ],
    better:
      'I’d persist every message with a sequence number. On reconnect the client sends the last number it saw and the server replays everything after it.',
  },
]

export const HOW_IT_WORKS_STEPS = [
  {
    num: '01',
    icon: 'file-up',
    title: 'Build your profile',
    description: 'Upload a PDF and review what was extracted.',
  },
  {
    num: '02',
    icon: 'sliders-horizontal',
    title: 'Set the round',
    description: 'Choose a role, format and difficulty.',
  },
  {
    num: '03',
    icon: 'mic',
    title: 'Take the interview',
    description: 'Speak or type. Questions adapt as you go.',
  },
  {
    num: '04',
    icon: 'chart-line',
    title: 'Review and retry',
    description: 'See what you missed, then answer it better.',
  },
]

export const FAQ_ITEMS = [
  {
    question: 'Can I practise without a resume?',
    answer: 'Yes. Skip the upload and start a general mock interview.',
  },
  {
    question: 'How are questions generated?',
    answer:
      'From your role, resume context and previous answers. Supported technical topics also use a curated knowledge base.',
  },
  {
    question: 'How are my answers evaluated?',
    answer: 'On four equally weighted criteria: correctness, relevance, clarity and completeness.',
  },
  {
    question: 'Can I retry a question?',
    answer: 'Yes. Your first answer stays as it was, and both attempts are compared.',
  },
  {
    question: 'Are my camera and microphone recorded?',
    answer:
      'Camera and voice features are planned. Any recording should ask for your explicit consent first.',
  },
]
