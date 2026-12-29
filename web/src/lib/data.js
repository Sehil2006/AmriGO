// Sample AUMS data for the AmriGO web client.
// The Android app talks directly to https://aumsam.amrita.edu with a native
// CookieJar. Browsers cannot do that cross-origin, so this standalone web
// edition ships a realistic local dataset and keeps every interaction
// (submissions, credits, cache, sessions) in browser storage instead.

import {
  DAY_MS,
  formatPortalDate,
  parsePortalDate,
  dueLabel,
  elapsedLabel,
  dayLabel,
  classesCanMiss,
  weightedOverallPercentage,
} from './format'

export const APP_VERSION = '0.7.0'

const score = (value) => ({ display: Number(value).toFixed(1), value: Number(value), status: 'SCORE' })
const np = () => ({ display: 'NP', value: null, status: 'NOT_PUBLISHED' })
const empty = () => ({ display: '', value: null, status: 'EMPTY' })

const course = (raw) => {
  const held = raw.held ?? raw.classesHeld ?? null
  const attended = raw.attended ?? raw.classesAttended ?? null
  const pct = held > 0 && attended != null ? (attended / held) * 100 : null
  const { held: _h, attended: _a, ...rest } = raw
  return {
    ...rest,
    classesHeld: held,
    classesAttended: attended,
    percentage: pct,
  }
}

export function buildDemoData(now = Date.now()) {
  const at = (offsetDays, hour = 23, minute = 59) => {
    const d = new Date(now + offsetDays * DAY_MS)
    d.setHours(hour, minute, 0, 0)
    return d.getTime()
  }
  const ago = (minutes) => now - minutes * 60000
  const portal = (ms) => formatPortalDate(ms)

  const profile = {
    name: 'Rahul Sharma',
    rollNumber: 'AM.SC.U4AIE20001',
    programBranch: 'B-Tech2026 AIE',
    username: 'rahul.sharma',
  }

  const semesters = [
    { id: 'sem2', label: 'Semester 2' },
    { id: 'sem1', label: 'Semester 1' },
  ]

  /* ----------------------------- Attendance ----------------------------- */
  const attendanceReports = {
    sem2: {
      semesterId: 'sem2',
      semesterLabel: 'Semester 2',
      fetchedAt: ago(2),
      courses: [
        course({
          code: '26AIE111',
          name: 'Object Oriented Programming in Java',
          type: 'Theory',
          academicPeriod: '2026-2027 Even Semester',
          examType: 'Regular',
          held: 18,
          attended: 14,
        }),
        course({
          code: '26MAT121',
          name: 'Discrete Mathematics',
          type: 'Theory',
          academicPeriod: '2026-2027 Even Semester',
          examType: 'Regular',
          held: 6,
          attended: 6,
        }),
        course({
          code: '26CSE112',
          name: 'Data Structures Laboratory',
          type: 'Lab',
          academicPeriod: '2026-2027 Even Semester',
          examType: 'Regular',
          held: 6,
          attended: 6,
        }),
        course({
          code: '26ENG101',
          name: 'Technical Communication',
          type: 'Theory',
          academicPeriod: '2026-2027 Even Semester',
          examType: 'Regular',
          held: 6,
          attended: 6,
        }),
      ],
    },
    sem1: {
      semesterId: 'sem1',
      semesterLabel: 'Semester 1',
      fetchedAt: ago(180),
      courses: [
        course({
          code: '22ADM101',
          name: 'Foundations of Indian Heritage',
          type: 'Theory',
          academicPeriod: '2026-2027 Odd Semester',
          examType: 'Regular',
          held: 20,
          attended: 19,
        }),
        course({
          code: '23ENG101',
          name: 'Technical Communication',
          type: 'Theory',
          academicPeriod: '2026-2027 Odd Semester',
          examType: 'Regular',
          held: 18,
          attended: 16,
        }),
        course({
          code: '23MAT117',
          name: 'Linear Algebra',
          type: 'Theory',
          academicPeriod: '2026-2027 Odd Semester',
          examType: 'Regular',
          held: 24,
          attended: 20,
        }),
        course({
          code: '23PHY119',
          name: 'Modern Physics',
          type: 'Theory',
          academicPeriod: '2026-2027 Odd Semester',
          examType: 'Regular',
          held: 22,
          attended: 12,
        }),
        course({
          code: '23CSE101',
          name: 'Computer Programming',
          type: 'Theory',
          academicPeriod: '2026-2027 Odd Semester',
          examType: 'Regular',
          held: 26,
          attended: 21,
        }),
        course({
          code: '23EEE101',
          name: 'Basic Electrical Engineering',
          type: 'Theory',
          academicPeriod: '2026-2027 Odd Semester',
          examType: 'Regular',
          held: 18,
          attended: 15,
        }),
        course({
          code: '23CSE102',
          name: 'Engineering Graphics',
          type: 'Lab',
          academicPeriod: '2026-2027 Odd Semester',
          examType: 'Regular',
          held: 16,
          attended: 11,
        }),
        course({
          code: '22AVP103',
          name: 'Amrita Value Programme',
          type: 'Theory',
          academicPeriod: '2026-2027 Odd Semester',
          examType: 'Regular',
          held: 8,
          attended: 8,
        }),
      ],
    },
  }
  for (const report of Object.values(attendanceReports)) {
    report.overallPercentage = weightedOverallPercentage(report.courses)
  }

  const exam = (examName, examType, cells) => ({
    examName,
    academicPeriod: '2026-2027 Even Semester',
    examType,
    cells,
  })

  /* -------------------------------- Marks ------------------------------- */
  const marksReports = {
    sem2: {
      semesterId: 'sem2',
      semesterLabel: 'Semester 2',
      fetchedAt: ago(3),
      courses: [
        { code: '26AIE111' },
        { code: '26MAT121' },
        { code: '26CSE112' },
        { code: '26ENG101' },
      ],
      components: [
        exam('Class Test I', 'Regular', [score(8.5), score(9.0), np(), score(7.5)]),
        exam('Class Test II', 'Regular', [score(7.0), score(10.0), np(), score(8.0)]),
        exam('Continuous Evaluation', 'Regular', [score(18.0), score(19.5), score(22.0), score(16.0)]),
        exam('Lab Evaluation', 'Lab', [empty(), empty(), score(24.0), empty()]),
        exam('Midterm Exam', 'Regular', [score(27.0), score(24.5), empty(), score(21.0)]),
        exam('Assignment', 'Regular', [np(), np(), np(), np()]),
      ],
    },
    sem1: {
      semesterId: 'sem1',
      semesterLabel: 'Semester 1',
      fetchedAt: ago(185),
      courses: [
        { code: '22ADM101' },
        { code: '23ENG101' },
        { code: '23MAT117' },
        { code: '23PHY119' },
        { code: '23CSE101' },
        { code: '23EEE101' },
        { code: '22AVP103' },
      ],
      components: [
        { examName: 'Class Test I', academicPeriod: '2026-2027 Odd Semester', examType: 'Regular', cells: [score(8.0), score(8.5), score(7.5), score(6.0), score(9.0), score(7.0), empty()] },
        { examName: 'Class Test II', academicPeriod: '2026-2027 Odd Semester', examType: 'Regular', cells: [score(9.0), score(9.0), score(8.0), score(5.5), score(8.5), score(7.5), empty()] },
        { examName: 'Continuous Evaluation', academicPeriod: '2026-2027 Odd Semester', examType: 'Regular', cells: [score(18.0), score(19.0), score(17.5), score(12.0), score(20.0), score(16.0), empty()] },
        { examName: 'Midterm Exam', academicPeriod: '2026-2027 Odd Semester', examType: 'Regular', cells: [score(28.0), score(30.0), score(26.0), score(18.0), score(32.0), score(25.0), empty()] },
        { examName: 'Assignment', academicPeriod: '2026-2027 Odd Semester', examType: 'Regular', cells: [score(9.0), np(), np(), np(), np(), np(), np()] },
        { examName: 'Quiz', academicPeriod: '2026-2027 Odd Semester', examType: 'Regular', cells: [np(), score(7.5), np(), np(), score(8.5), np(), np()] },
      ],
    },
  }

  /* ------------------------------- Grades ------------------------------- */
  const gradeRow = (courseCode, courseName, grade, type = 'Regular', period = '2026-2027 Even Semester') => ({
    semester: period,
    courseCode,
    courseName,
    academicTermPeriod: period,
    type,
    grade,
  })

  const gradesReports = {
    sem2: {
      semesterId: 'sem2',
      semesterLabel: 'Semester 2',
      status: '',
      fetchedAt: ago(4),
      officialCgpa: 8.74,
      officialSgpa: null,
      entries: [
        gradeRow('26AIE111', 'Object Oriented Programming in Java', 'A'),
        gradeRow('26MAT121', 'Discrete Mathematics', 'B+'),
        gradeRow('26CSE112', 'Data Structures Laboratory', 'A+', 'Lab'),
        gradeRow('26ENG101', 'Technical Communication', 'O'),
      ],
    },
    sem1: {
      semesterId: 'sem1',
      semesterLabel: 'Semester 1',
      status: '',
      fetchedAt: ago(190),
      officialCgpa: 8.61,
      officialSgpa: null,
      entries: [
        gradeRow('22ADM101', 'Foundations of Indian Heritage', 'A', 'Regular', '2026-2027 Odd Semester'),
        gradeRow('23ENG101', 'Technical Communication', 'A+', 'Regular', '2026-2027 Odd Semester'),
        gradeRow('23MAT117', 'Linear Algebra', 'B+', 'Regular', '2026-2027 Odd Semester'),
        gradeRow('23PHY119', 'Modern Physics', 'F', 'Regular', '2026-2027 Odd Semester'),
        gradeRow('23CSE101', 'Computer Programming', 'O', 'Regular', '2026-2027 Odd Semester'),
        gradeRow('23EEE101', 'Basic Electrical Engineering', 'A', 'Regular', '2026-2027 Odd Semester'),
        gradeRow('22AVP103', 'Amrita Value Programme', 'A+', 'Regular', '2026-2027 Odd Semester'),
        gradeRow('23ENV300', 'Environmental Science', 'P', 'P/F', '2026-2027 Odd Semester'),
      ],
    },
  }

  /* -------------------------------- Sites ------------------------------- */
  const site = (id, courseCode, title, termTitle, extra = {}) => ({
    id,
    courseCode,
    title: `${courseCode} ${title}`,
    termTitle,
    hasResources: true,
    hasAssignments: true,
    ...extra,
  })

  const siteTerms = [
    {
      title: '2026-2027 Even Semester',
      chipLabel: 'Semester 2',
      sites: [
        site('site-26AIE111', '26AIE111', 'Object Oriented Programming in Java', '2026-2027 Even Semester'),
        site('site-26MAT121', '26MAT121', 'Discrete Mathematics', '2026-2027 Even Semester'),
        site('site-26CSE112', '26CSE112', 'Data Structures Laboratory', '2026-2027 Even Semester'),
        site('site-26ENG101', '26ENG101', 'Technical Communication', '2026-2027 Even Semester'),
      ],
    },
    {
      title: '2026-2027 Odd Semester',
      chipLabel: 'Semester 1',
      sites: [
        site('site-22ADM101', '22ADM101', 'Foundations of Indian Heritage', '2026-2027 Odd Semester'),
        site('site-23ENG101', '23ENG101', 'Technical Communication', '2026-2027 Odd Semester'),
        site('site-23MAT117', '23MAT117', 'Linear Algebra', '2026-2027 Odd Semester'),
        site('site-23PHY119', '23PHY119', 'Modern Physics', '2026-2027 Odd Semester'),
        site('site-23CSE101', '23CSE101', 'Computer Programming', '2026-2027 Odd Semester'),
        site('site-23EEE101', '23EEE101', 'Basic Electrical Engineering', '2026-2027 Odd Semester'),
      ],
    },
  ]

  /* ------------------------------ Resources ----------------------------- */
  const resources = {
    'site-26AIE111': {
      '': [
        { name: 'Course Outline.pdf', isFolder: false, meta: '182 KB' },
        { name: 'Module 1 - OOP Basics', isFolder: true },
        { name: 'Module 2 - Collections', isFolder: true },
        { name: 'Lecture01_Intro.pptx', isFolder: false, meta: '2.1 MB' },
        { name: 'Marks_Template.xlsx', isFolder: false, meta: '24 KB' },
      ],
      'Module 1 - OOP Basics': [
        { name: 'Java_OOP_Notes.pdf', isFolder: false, meta: '1.4 MB' },
        { name: 'Lab1_Classes.pdf', isFolder: false, meta: '420 KB' },
        { name: 'Encapsulation_Demo.zip', isFolder: false, meta: '86 KB' },
        { name: 'Practice', isFolder: true },
      ],
      'Module 1 - OOP Basics/Practice': [
        {
          name: 'BankAccount.java',
          isFolder: false,
          meta: '2.4 KB',
          content:
            'public class BankAccount {\n    private double balance;\n\n    public BankAccount(double opening) {\n        if (opening < 0) throw new IllegalArgumentException("Negative opening balance");\n        this.balance = opening;\n    }\n\n    public void deposit(double amount) {\n        if (amount <= 0) throw new IllegalArgumentException("Deposit must be positive");\n        balance += amount;\n    }\n\n    public boolean withdraw(double amount) {\n        if (amount <= 0 || amount > balance) return false;\n        balance -= amount;\n        return true;\n    }\n\n    @Override\n    public String toString() {\n        return String.format("BankAccount[balance=%.2f]", balance);\n    }\n}',
        },
        {
          name: 'ShapeHierarchy.java',
          isFolder: false,
          meta: '3.1 KB',
          content:
            'abstract class Shape {\n    abstract double area();\n    abstract double perimeter();\n}\n\nclass Circle extends Shape {\n    private final double radius;\n    Circle(double radius) { this.radius = radius; }\n    double area() { return Math.PI * radius * radius; }\n    double perimeter() { return 2 * Math.PI * radius; }\n}\n\nclass Rectangle extends Shape {\n    private final double w, h;\n    Rectangle(double w, double h) { this.w = w; this.h = h; }\n    double area() { return w * h; }\n    double perimeter() { return 2 * (w + h); }\n}',
        },
      ],
      'Module 2 - Collections': [
        { name: 'Collections_Framework.pdf', isFolder: false, meta: '1.1 MB' },
        { name: 'Lab2_Collections.pdf', isFolder: false, meta: '386 KB' },
        { name: 'StudentRecords.java', isFolder: false, meta: '4.2 KB', content: '// Starter code for Lab Exercise 2\nimport java.util.*;\n\npublic class StudentRecords {\n    private final Map<String, Integer> marks = new HashMap<>();\n    public void put(String roll, int mark) { marks.put(roll, mark); }\n    public Map<String, Integer> sorted() { return new TreeMap<>(marks); }\n}' },
      ],
    },
    'site-26MAT121': {
      '': [
        { name: 'Course_Handout.pdf', isFolder: false, meta: '210 KB' },
        { name: 'Unit 1 - Logic', isFolder: true },
        { name: 'Unit 2 - Relations', isFolder: true },
        { name: 'Formula_Sheet.pdf', isFolder: false, meta: '96 KB' },
      ],
      'Unit 1 - Logic': [
        { name: 'Lecture_Notes_Logic.pdf', isFolder: false, meta: '920 KB' },
        { name: 'Truth_Tables_Practice.pdf', isFolder: false, meta: '144 KB' },
      ],
      'Unit 2 - Relations': [
        { name: 'Relations_Handout.pdf', isFolder: false, meta: '510 KB' },
        { name: 'Hasse_Diagrams.pptx', isFolder: false, meta: '1.8 MB' },
      ],
    },
    'site-26CSE112': {
      '': [
        { name: 'Lab_Manual.pdf', isFolder: false, meta: '760 KB' },
        { name: 'Lab_Record_Template.docx', isFolder: false, meta: '42 KB' },
        { name: 'Week 1 - Linked Lists', isFolder: true },
        { name: 'Week 2 - Stacks & Queues', isFolder: true },
      ],
      'Week 1 - Linked Lists': [
        { name: 'SinglyLinkedList.java', isFolder: false, meta: '3.8 KB', content: 'public class SinglyLinkedList<T> {\n    private static class Node<T> {\n        T data; Node<T> next;\n        Node(T data) { this.data = data; }\n    }\n    private Node<T> head;\n    private int size;\n    public void addFirst(T value) {\n        Node<T> node = new Node<>(value);\n        node.next = head;\n        head = node;\n        size++;\n    }\n    public int size() { return size; }\n}' },
        { name: 'Week1_Experiments.pdf', isFolder: false, meta: '230 KB' },
      ],
      'Week 2 - Stacks & Queues': [
        { name: 'Stack_Array.java', isFolder: false, meta: '2.9 KB', content: 'public class Stack_Array {\n    private final int[] data;\n    private int top = -1;\n    public Stack_Array(int capacity) { data = new int[capacity]; }\n    public void push(int value) {\n        if (top + 1 == data.length) throw new IllegalStateException("Stack full");\n        data[++top] = value;\n    }\n    public int pop() {\n        if (top < 0) throw new IllegalStateException("Stack empty");\n        return data[top--];\n    }\n}' },
        { name: 'Week2_Experiments.pdf', isFolder: false, meta: '190 KB' },
      ],
    },
    'site-26ENG101': {
      '': [
        { name: 'Course_Syllabus.pdf', isFolder: false, meta: '168 KB' },
        { name: 'Technical_Writing_Guide.pdf', isFolder: false, meta: '1.6 MB' },
        { name: 'Presentation_Rubric.pdf', isFolder: false, meta: '210 KB' },
      ],
    },
  }

  const simpleSiteResources = (prefix, items) => ({
    '': [
      { name: 'Course_Syllabus.pdf', isFolder: false, meta: '164 KB' },
      { name: `${prefix}_Notes.pdf`, isFolder: false, meta: '980 KB' },
      ...items.map((name) => ({ name, isFolder: false, meta: '320 KB' })),
    ],
  })

  resources['site-22ADM101'] = {
    '': [
      { name: 'Course_Syllabus.pdf', isFolder: false, meta: '164 KB' },
      { name: 'Unit 1 - Indus Valley', isFolder: true },
      { name: 'Reading_List.pdf', isFolder: false, meta: '122 KB' },
    ],
    'Unit 1 - Indus Valley': [
      { name: 'Harappan_Civilisation.pdf', isFolder: false, meta: '2.2 MB' },
      { name: 'Field_Visit_Guidelines.pdf', isFolder: false, meta: '210 KB' },
    ],
  }
  resources['site-23ENG101'] = simpleSiteResources('Technical_Communication', ['Report_Writing.pdf', 'Email_Etiquette.pdf'])
  resources['site-23MAT117'] = simpleSiteResources('Linear_Algebra', ['Matrix_Operations.pdf', 'Eigenvalues_Notes.pdf'])
  resources['site-23PHY119'] = simpleSiteResources('Modern_Physics', ['Quantum_Basics.pdf', 'Lab_Manual.pdf'])
  resources['site-23CSE101'] = simpleSiteResources('Computer_Programming', ['C_Basics.pdf', 'Pointers_Guide.pdf'])
  resources['site-23EEE101'] = simpleSiteResources('Basic_Electrical', ['Circuit_Laws.pdf', 'Network_Theorems.pdf'])

  /* ----------------------------- Assignments ---------------------------- */
  const resource = (name, meta) => ({ name, meta })
  const assignment = (raw) => ({
    allowTextSubmission: true,
    additionalResources: [],
    resubmissionsAllowed: '0',
    acceptResubmissionUntil: null,
    gradeScale: 'No Grade',
    seed: { kind: 'none', text: '', files: [] },
    ...raw,
  })

  const assignments = [
    assignment({
      id: 'aie-lab1',
      siteId: 'site-26AIE111',
      courseCode: '26AIE111',
      title: 'Lab Exercise 1 — Classes & Objects',
      openDate: portal(at(-9, 9, 0)),
      dueDate: portal(at(-2, 23, 59)),
      instructions:
        'Design a Java class BankAccount with private fields, a constructor, deposit and withdraw methods, and a clear toString() summary. Submit the source file and a short write-up of your test cases.',
      additionalResources: [resource('Lab1_Handout.pdf', '420 KB')],
      text: 'Implemented BankAccount with deposit, withdraw and balance enquiry. Added input validation for negative amounts and verified with 6 test cases.',
      files: [resource('BankAccount.java', '2.4 KB'), resource('Lab1_Report.pdf', '318 KB')],
      seed: {
        kind: 'submitted',
        submittedAt: at(-2, 11, 40),
        text: 'Implemented BankAccount with deposit, withdraw and balance enquiry. Added input validation for negative amounts and verified with 6 test cases.',
        files: [resource('BankAccount.java', '2.4 KB'), resource('Lab1_Report.pdf', '318 KB')],
      },
    }),
    assignment({
      id: 'aie-a1',
      siteId: 'site-26AIE111',
      courseCode: '26AIE111',
      title: 'Assignment 1 — Interfaces & Abstract Classes',
      openDate: portal(at(-5, 9, 0)),
      dueDate: portal(at(1, 23, 59)),
      instructions:
        'Explain when to prefer an interface over an abstract class in Java. Illustrate with a Shape hierarchy and include at least one default method. Submit a PDF report of 3–4 pages.',
      additionalResources: [
        resource('Rubric_Assignment1.pdf', '180 KB'),
        resource('UML_Template.png', '122 KB'),
      ],
      resubmissionsAllowed: '1',
      acceptResubmissionUntil: portal(at(3, 23, 59)),
      gradeScale: 'Letter Grade',
      text: 'Started comparing abstract classes and interfaces for the Shape hierarchy.\n\nTODO: add the default method example and finish the UML diagram.',
      files: [resource('Draft_Report.docx', '46 KB')],
      seed: {
        kind: 'draft',
        submittedAt: null,
        text: 'Started comparing abstract classes and interfaces for the Shape hierarchy.\n\nTODO: add the default method example and finish the UML diagram.',
        files: [resource('Draft_Report.docx', '46 KB')],
      },
    }),
    assignment({
      id: 'aie-lab2',
      siteId: 'site-26AIE111',
      courseCode: '26AIE111',
      title: 'Lab Exercise 2 — Collections Framework',
      openDate: portal(at(-1, 9, 0)),
      dueDate: portal(at(4, 23, 59)),
      instructions:
        'Implement a student record manager using ArrayList, HashMap and TreeSet. Demonstrate sorting with a custom Comparator and submit the source files with sample output.',
      additionalResources: [resource('Collections_Cheatsheet.pdf', '204 KB')],
      resubmissionsAllowed: '1',
      acceptResubmissionUntil: portal(at(6, 23, 59)),
    }),
    assignment({
      id: 'aie-lab0',
      siteId: 'site-26AIE111',
      courseCode: '26AIE111',
      title: 'Case Study — Design Patterns',
      openDate: portal(at(-12, 9, 0)),
      dueDate: portal(at(-5, 23, 59)),
      instructions:
        'Pick one creational or behavioural design pattern, describe a real-world use case in two pages, and include a small Java snippet.',
      additionalResources: [resource('CaseStudy_Brief.pdf', '260 KB')],
      resubmissionsAllowed: '1',
      acceptResubmissionUntil: portal(at(2, 23, 59)),
    }),
    assignment({
      id: 'mat-ps1',
      siteId: 'site-26MAT121',
      courseCode: '26MAT121',
      title: 'Problem Set 1 — Logic and Proofs',
      openDate: portal(at(-11, 9, 0)),
      dueDate: portal(at(-4, 23, 59)),
      instructions:
        'Solve the questions on propositional logic, rules of inference and proof techniques. Upload a single PDF with clear steps.',
      additionalResources: [resource('PS1_Questions.pdf', '340 KB')],
      allowTextSubmission: false,
      gradeScale: 'Letter Grade',
      files: [resource('PS1_Solutions.pdf', '1.2 MB')],
      seed: {
        kind: 'submitted',
        submittedAt: at(-3, 18, 20),
        text: '',
        files: [resource('PS1_Solutions.pdf', '1.2 MB')],
      },
    }),
    assignment({
      id: 'mat-ps2',
      siteId: 'site-26MAT121',
      courseCode: '26MAT121',
      title: 'Problem Set 2 — Relations & Functions',
      openDate: portal(at(-2, 9, 0)),
      dueDate: portal(at(2, 23, 59)),
      instructions:
        'Solve all problems on equivalence relations, partial orders and bijections. Show every step clearly and upload a single PDF.',
      additionalResources: [resource('PS2_Questions.pdf', '290 KB')],
      resubmissionsAllowed: '1',
      acceptResubmissionUntil: portal(at(4, 23, 59)),
      gradeScale: 'Letter Grade',
    }),
    assignment({
      id: 'mat-quiz',
      siteId: 'site-26MAT121',
      courseCode: '26MAT121',
      title: 'Quiz 1 — Propositional Logic (Online)',
      openDate: portal(at(-1, 18, 0)),
      dueDate: portal(at(-1, 23, 59)),
      allowTextSubmission: false,
      instructions:
        'The quiz opens at 6:00 PM and closes at 11:59 PM. It covers propositional logic and truth tables. Attempt it from the AUMS portal.',
      files: [],
      seed: {
        kind: 'submitted',
        submittedAt: at(-1, 19, 5),
        text: '',
        files: [],
      },
    }),
    assignment({
      id: 'cse-rec1',
      siteId: 'site-26CSE112',
      courseCode: '26CSE112',
      title: 'Lab Record — Week 1',
      openDate: portal(at(-12, 9, 0)),
      dueDate: portal(at(-6, 23, 59)),
      instructions:
        'Upload the signed lab record pages for Week 1 experiments (singly linked list operations) as a single PDF.',
      additionalResources: [resource('Week1_Experiments.pdf', '230 KB')],
      allowTextSubmission: false,
      files: [resource('DSA_Week1.pdf', '860 KB')],
      seed: {
        kind: 'submitted',
        submittedAt: at(-6, 17, 45),
        text: '',
        files: [resource('DSA_Week1.pdf', '860 KB')],
      },
    }),
    assignment({
      id: 'cse-rec2',
      siteId: 'site-26CSE112',
      courseCode: '26CSE112',
      title: 'Lab Record — Week 2',
      openDate: portal(at(-1, 9, 0)),
      dueDate: portal(at(3, 23, 59)),
      instructions:
        'Complete the Week 2 experiments on stacks and queues. Upload the lab record PDF and add a short note describing any observations.',
      additionalResources: [resource('Week2_Experiments.pdf', '190 KB')],
      resubmissionsAllowed: '1',
      acceptResubmissionUntil: portal(at(5, 23, 59)),
      text: 'Completed stack using array and queue using linked list. Pending: complexity comparison table.',
      files: [resource('DSA_Week2.pdf', '540 KB')],
      seed: {
        kind: 'draft',
        submittedAt: null,
        text: 'Completed stack using array and queue using linked list. Pending: complexity comparison table.',
        files: [resource('DSA_Week2.pdf', '540 KB')],
      },
    }),
    assignment({
      id: 'eng-pres',
      siteId: 'site-26ENG101',
      courseCode: '26ENG101',
      title: 'Group Presentation — Technical Writing',
      openDate: portal(at(-2, 9, 0)),
      dueDate: portal(at(5, 23, 59)),
      instructions:
        'In teams of four, prepare a 6-slide presentation on a technical writing topic assigned in class. Upload the slide deck and a one-page outline.',
      additionalResources: [resource('Presentation_Rubric.pdf', '210 KB')],
      resubmissionsAllowed: '1',
      acceptResubmissionUntil: portal(at(7, 23, 59)),
      gradeScale: 'Letter Grade',
    }),
    assignment({
      id: 'eng-reflect',
      siteId: 'site-26ENG101',
      courseCode: '26ENG101',
      title: 'Reading Reflection',
      openDate: portal(at(-10, 9, 0)),
      dueDate: portal(at(-4, 23, 59)),
      instructions:
        'Write a 300-word reflection on the audience-analysis chapter. Submit as a PDF or DOCX.',
      text: 'The chapter on audience analysis changed how I structure technical emails. Thinking about what the reader already knows makes every paragraph shorter and clearer.',
      files: [resource('Reflection_Unit1.docx', '38 KB')],
      seed: {
        kind: 'submitted',
        submittedAt: at(-4, 20, 15),
        text: 'The chapter on audience analysis changed how I structure technical emails. Thinking about what the reader already knows makes every paragraph shorter and clearer.',
        files: [resource('Reflection_Unit1.docx', '38 KB')],
      },
    }),
    assignment({
      id: 'adm-report',
      siteId: 'site-22ADM101',
      courseCode: '22ADM101',
      title: 'Heritage Field Report',
      openDate: portal(at(-40, 9, 0)),
      dueDate: portal(at(-32, 23, 59)),
      instructions: 'Submit a 4-page report from your visit to a heritage site.',
      allowTextSubmission: false,
      files: [resource('Heritage_Report.pdf', '2.1 MB')],
      seed: { kind: 'submitted', submittedAt: at(-33, 16, 10), text: '', files: [resource('Heritage_Report.pdf', '2.1 MB')] },
    }),
    assignment({
      id: 'eng-proposal',
      siteId: 'site-23ENG101',
      courseCode: '23ENG101',
      title: 'Technical Proposal Draft',
      openDate: portal(at(-35, 9, 0)),
      dueDate: portal(at(-30, 23, 59)),
      instructions: 'Write a short technical proposal for a campus improvement.',
      files: [resource('Proposal.pdf', '410 KB')],
      seed: { kind: 'submitted', submittedAt: at(-31, 19, 30), text: 'Proposal for a solar-powered study kiosk in the library annex.', files: [resource('Proposal.pdf', '410 KB')] },
    }),
    assignment({
      id: 'mat-tutorial1',
      siteId: 'site-23MAT117',
      courseCode: '23MAT117',
      title: 'Tutorial Sheet 1',
      openDate: portal(at(-38, 9, 0)),
      dueDate: portal(at(-34, 23, 59)),
      instructions: 'Solve the tutorial sheet on matrix algebra.',
      allowTextSubmission: false,
      files: [resource('Tutorial1_Solutions.pdf', '760 KB')],
      seed: { kind: 'submitted', submittedAt: at(-34, 21, 0), text: '', files: [resource('Tutorial1_Solutions.pdf', '760 KB')] },
    }),
    assignment({
      id: 'phy-record',
      siteId: 'site-23PHY119',
      courseCode: '23PHY119',
      title: 'Physics Lab Record',
      openDate: portal(at(-40, 9, 0)),
      dueDate: portal(at(-28, 23, 59)),
      instructions: 'Upload the complete lab record for the optics experiments.',
      allowTextSubmission: false,
      files: [resource('Physics_Record.pdf', '1.8 MB')],
      seed: { kind: 'submitted', submittedAt: at(-28, 17, 20), text: '', files: [resource('Physics_Record.pdf', '1.8 MB')] },
    }),
    assignment({
      id: 'cse-prog1',
      siteId: 'site-23CSE101',
      courseCode: '23CSE101',
      title: 'Programming Assignment 1',
      openDate: portal(at(-40, 9, 0)),
      dueDate: portal(at(-36, 23, 59)),
      instructions: 'Implement the assigned C programs and upload a zip archive.',
      allowTextSubmission: false,
      files: [resource('C_Assignments.zip', '96 KB')],
      seed: { kind: 'submitted', submittedAt: at(-36, 15, 0), text: '', files: [resource('C_Assignments.zip', '96 KB')] },
    }),
    assignment({
      id: 'eee-worksheet',
      siteId: 'site-23EEE101',
      courseCode: '23EEE101',
      title: 'Circuit Analysis Worksheet',
      openDate: portal(at(-39, 9, 0)),
      dueDate: portal(at(-33, 23, 59)),
      instructions: 'Solve and upload the circuit analysis worksheet.',
      files: [resource('Circuit_Worksheet.pdf', '520 KB')],
      seed: { kind: 'submitted', submittedAt: at(-33, 18, 40), text: 'Solved using mesh analysis and verified with nodal analysis.', files: [resource('Circuit_Worksheet.pdf', '520 KB')] },
    }),
  ]

  return {
    now,
    profile,
    semesters,
    currentSemesterId: 'sem2',
    attendanceReports,
    marksReports,
    gradesReports,
    siteTerms,
    resources,
    assignments,
    profilePhoto: null,
    updateState: {
      currentVersion: APP_VERSION,
      latestVersion: APP_VERSION,
      checkedAt: null,
    },
  }
}

/* ---------------------------------------------------------------------- */
/* Assignment overlays (local "submissions" stored in localStorage)        */
/* ---------------------------------------------------------------------- */

export function resolveAssignment(assignment, overlay) {
  const seed = assignment.seed || { kind: 'none', text: '', files: [] }
  const active = overlay && (overlay.kind === 'draft' || overlay.kind === 'submitted')
  const kind = active ? overlay.kind : seed.kind
  const submittedAt = active ? overlay.submittedAt ?? null : seed.submittedAt ?? null
  const text = active ? overlay.text ?? '' : seed.text ?? ''
  const files = active ? overlay.files ?? [] : seed.files ?? []
  const updatedAt = active ? overlay.updatedAt ?? null : null

  let status
  let isSubmitted = false
  let isDraft = false
  if (kind === 'submitted') {
    isSubmitted = true
    status = `Submitted ${formatPortalDate(submittedAt || Date.now())}`
  } else if (kind === 'draft') {
    isDraft = true
    status = 'Draft — In progress'
  } else {
    status = 'Not Submitted'
  }

  const resubmitAllowed = String(assignment.resubmissionsAllowed ?? '0') === '1'
  const canSubmit = kind === 'none' || kind === 'draft' || (kind === 'submitted' && resubmitAllowed)
  const dueMs = parsePortalDate(assignment.dueDate)
  const openMs = parsePortalDate(assignment.openDate)

  return {
    id: assignment.id,
    siteId: assignment.siteId,
    courseCode: assignment.courseCode,
    title: assignment.title,
    status,
    isSubmitted,
    isDraft,
    kind,
    openDate: assignment.openDate,
    dueDate: assignment.dueDate,
    dueMs,
    openMs,
    submittedAt: kind === 'submitted' ? submittedAt : null,
    submittedDate: kind === 'submitted' && submittedAt ? formatPortalDate(submittedAt) : null,
    submittedBy: kind === 'submitted' ? 'Rahul Sharma' : null,
    resubmissionsAllowed: assignment.resubmissionsAllowed ?? '0',
    acceptResubmissionUntil: assignment.acceptResubmissionUntil,
    gradeScale: assignment.gradeScale || 'No Grade',
    instructions: assignment.instructions || '',
    additionalResources: assignment.additionalResources || [],
    submissionAttachments: files,
    submissionText: text,
    allowTextSubmission: assignment.allowTextSubmission !== false,
    canSubmit,
    updatedAt,
    dueMsRaw: dueMs,
    openMsRaw: openMs,
  }
}

export function siteAssignments(data, siteId, submissions) {
  return data.assignments
    .filter((a) => a.siteId === siteId)
    .map((a) => resolveAssignment(a, submissions?.[a.id]))
}

export function allAssignments(data, submissions) {
  return data.assignments.map((a) => resolveAssignment(a, submissions?.[a.id]))
}

/* ---------------------------------------------------------------------- */
/* Home feed assembly (mirrors HomeFeedBuilder)                            */
/* ---------------------------------------------------------------------- */

const DUE_WINDOW_MS = 7 * DAY_MS
const RECENT_WINDOW_MS = 7 * DAY_MS
const MAX_ASSIGNMENTS = 5

export function buildHomeFeed({ data, now, submissions, seen }) {
  const attendanceReport = data.attendanceReports[data.currentSemesterId]
  const marksReport = data.marksReports[data.currentSemesterId]
  const gradesReport = data.gradesReports[data.currentSemesterId]
  const currentTerm = data.siteTerms[0]
  const currentSites = currentTerm?.sites || []
  const courseCodes = new Set(currentSites.map((s) => s.courseCode))

  // Home attendance summary (same rules as HomeFeedBuilder.attendanceSummary)
  let attendance = null
  if (attendanceReport) {
    const scored = attendanceReport.courses.filter((c) => c.percentage != null)
    if (scored.length > 0 || attendanceReport.overallPercentage != null) {
      const low = scored.filter((c) => (c.percentage ?? 0) < 75)
      const close = scored.filter(
        (c) => (c.percentage ?? 0) >= 75 && (classesCanMiss(c) ?? Number.MAX_VALUE) <= 1,
      )
      const severity = low.length > 0 ? 'DANGER' : close.length > 0 ? 'CAREFUL' : 'SAFE'
      const held = attendanceReport.courses.reduce((s, c) => s + (c.classesHeld ?? 0), 0)
      const attended = attendanceReport.courses.reduce((s, c) => s + (c.classesAttended ?? 0), 0)
      const missables = scored
        .map((c) => classesCanMiss(c))
        .filter((v) => v != null)
      attendance = {
        overallPercentage:
          attendanceReport.overallPercentage ?? weightedOverallPercentage(attendanceReport.courses),
        severity,
        lowCourses: low,
        closeCourses: close,
        semesterLabel: attendanceReport.semesterLabel,
        fetchedAt: attendanceReport.fetchedAt,
        attendedClasses: held > 0 ? attended : null,
        heldClasses: held > 0 ? held : null,
        absentClasses: held > 0 ? Math.max(0, held - attended) : null,
        classesCanMiss: missables.length > 0 ? Math.min(...missables) : null,
      }
    }
  }

  // Assignment feed items
  const resolved = data.assignments
    .filter((a) => courseCodes.has(a.courseCode))
    .map((a) => resolveAssignment(a, submissions?.[a.id]))

  const drafts = []
  const overdue = []
  const dueSoon = []
  const upcoming = []
  const submitted = []

  for (const item of resolved) {
    const openAt = item.openMsRaw
    const dueAt = item.dueMsRaw
    if (item.kind === 'submitted') {
      const shownAt = item.submittedAt || now
      if (now - shownAt > RECENT_WINDOW_MS) continue
      const key = `submitted:${item.id}`
      submitted.push({
        key,
        memberKeys: [key],
        eventAt: shownAt,
        isNew: !seen[key],
        kind: 'assignment',
        status: 'SUBMITTED',
        statusLabel: 'SUBMITTED',
        title: item.title,
        courseCode: item.courseCode,
        timeLabel: elapsedLabel(now, shownAt),
        assignment: item,
      })
      continue
    }
    if (item.kind === 'draft') {
      const key = `draft:${item.id}`
      drafts.push({
        key,
        memberKeys: [key],
        eventAt: dueAt ?? openAt ?? now,
        isNew: !seen[key],
        kind: 'assignment',
        status: 'DRAFT',
        statusLabel: 'DRAFT · IN PROGRESS',
        title: item.title,
        courseCode: item.courseCode,
        timeLabel: null,
        assignment: item,
      })
      continue
    }
    if (dueAt != null && dueAt >= now && dueAt - now <= DUE_WINDOW_MS) {
      const key = `due:${item.id}`
      dueSoon.push({
        key,
        memberKeys: [key],
        eventAt: dueAt,
        isNew: !seen[key],
        kind: 'assignment',
        status: 'PENDING',
        statusLabel: dueLabel(now, dueAt),
        title: item.title,
        courseCode: item.courseCode,
        timeLabel: null,
        assignment: item,
      })
      continue
    }
    if (dueAt != null && dueAt < now && dueAt >= now - RECENT_WINDOW_MS) {
      const key = `due:${item.id}`
      overdue.push({
        key,
        memberKeys: [key],
        eventAt: dueAt,
        isNew: !seen[key],
        kind: 'assignment',
        status: 'PENDING',
        statusLabel: `OVERDUE · Due ${dayLabel(dueAt)}`,
        title: item.title,
        courseCode: item.courseCode,
        timeLabel: null,
        assignment: item,
      })
      continue
    }
    if (dueAt != null && dueAt > now + DUE_WINDOW_MS) {
      const key = `due:${item.id}`
      upcoming.push({
        key,
        memberKeys: [key],
        eventAt: dueAt,
        isNew: !seen[key],
        kind: 'assignment',
        status: 'PENDING',
        statusLabel: dueLabel(now, dueAt),
        title: item.title,
        courseCode: item.courseCode,
        timeLabel: null,
        assignment: item,
      })
    }
  }

  const assignmentsFeed = [
    ...drafts.sort((a, b) => a.eventAt - b.eventAt),
    ...overdue.sort((a, b) => b.eventAt - a.eventAt),
    ...dueSoon.sort((a, b) => a.eventAt - b.eventAt),
    ...upcoming.sort((a, b) => a.eventAt - b.eventAt),
    ...submitted.sort((a, b) => b.eventAt - a.eventAt),
  ].slice(0, MAX_ASSIGNMENTS)

  // Marks & grades announcement cards
  const updates = []
  if (marksReport) {
    const codes = marksReport.courses.map((c) => c.code)
    const key = `marks-summary:${marksReport.semesterId}:${codes.join(',')}`
    updates.push({
      key,
      memberKeys: [key],
      eventAt: marksReport.fetchedAt,
      isNew: !seen[key],
      kind: 'marks',
      eyebrow: 'MARKS PUBLISHED',
      semesterLabel: marksReport.semesterLabel,
      courseCodes: codes,
      courseCount: codes.length,
    })
  }
  if (gradesReport && gradesReport.entries.length > 0) {
    const codes = Array.from(new Set(gradesReport.entries.map((e) => e.courseCode)))
    const key = `grades-summary:${gradesReport.semesterId}:${codes.join(',')}`
    updates.push({
      key,
      memberKeys: [key],
      eventAt: gradesReport.fetchedAt,
      isNew: !seen[key],
      kind: 'grades',
      eyebrow: 'GRADES PUBLISHED',
      semesterLabel: gradesReport.semesterLabel,
      courseCodes: codes,
      courseCount: codes.length,
    })
  }
  updates.sort((a, b) => b.eventAt - a.eventAt)

  const pendingAssignments = resolved.filter((item) => {
    if (item.kind === 'submitted') return false
    if (item.kind === 'draft') return true
    return item.dueMsRaw != null && item.dueMsRaw >= now
  }).length

  const lastSyncedAt = Math.max(
    attendanceReport?.fetchedAt || 0,
    marksReport?.fetchedAt || 0,
    gradesReport?.fetchedAt || 0,
    data.sitesFetchedAt || 0,
  ) || null

  const feedMarker = updates.reduce((max, u) => Math.max(max, u.eventAt), 0)

  return {
    attendance,
    assignments: assignmentsFeed,
    updates,
    lastSyncedAt,
    overview: {
      courseCount: currentSites.length || attendanceReport?.courses.length || 0,
      atRiskCount: attendance ? attendance.lowCourses.length + attendance.closeCourses.length : 0,
      pendingAssignments,
    },
    allKeys: [...assignmentsFeed, ...updates].flatMap((item) => item.memberKeys),
    feedMarker,
  }
}

export function findAssignmentContext(data, assignmentId) {
  const a = data.assignments.find((item) => item.id === assignmentId)
  if (!a) return null
  let termIndex = 0
  let site = null
  data.siteTerms.forEach((term, ti) => {
    const found = term.sites.find((s) => s.id === a.siteId)
    if (found) {
      termIndex = ti
      site = found
    }
  })
  if (!site) return null
  return { termTitle: data.siteTerms[termIndex].title, site }
}
