-- Sample OA-style questions (Aptitude, OS, DBMS, CN, OOPS) for a fresh database.
-- Run after db/schema.sql. Safe to run more than once: a question whose title already exists is skipped.
--   psql "$DATABASE_URL" -f db/sample-problems.sql      (or paste into your provider's SQL editor)

INSERT INTO problems (title, description, problem_type, additional_info, solution, difficulty, category, sub_category, company, status)
SELECT v.title, v.description, v.problem_type, v.additional_info, v.solution, v.difficulty, v.category, v.sub_category, v.company, 'Live'
FROM (VALUES
 -- Aptitude
 ('Successive discounts', 'A shop gives two successive discounts of 20% and 10% on a marked price. What is the single equivalent discount?', 'MCQ',
  '{"options":["28%","30%","27%","25%"],"answer":"28%"}', 'Net factor = 0.8 x 0.9 = 0.72, so the equivalent discount is 1 - 0.72 = 28%.', 'Easy', 'Aptitude', 'Percentages', 'TCS'),
 ('Train crossing a pole', 'A 240 m long train crosses a pole in 12 seconds. What is its speed in km/h?', 'Integer',
  '{"answer":"72"}', 'Speed = 240/12 = 20 m/s = 20 x 18/5 = 72 km/h.', 'Easy', 'Aptitude', 'Time Speed Distance', 'Infosys'),
 ('Work together', 'A can finish a job in 12 days and B in 18 days. In how many days can they finish it working together?', 'MCQ',
  '{"options":["7.2 days","6 days","8 days","9 days"],"answer":"7.2 days"}', 'Rates: 1/12 + 1/18 = 5/36 per day, so time = 36/5 = 7.2 days.', 'Medium', 'Aptitude', 'Time and Work', 'Accenture'),
 ('Probability of two heads', 'Three fair coins are tossed. What is the probability of getting exactly two heads?', 'MCQ',
  '{"options":["3/8","1/2","1/4","3/4"],"answer":"3/8"}', 'Outcomes with exactly two heads: HHT, HTH, THH = 3 of 8.', 'Medium', 'Aptitude', 'Probability', 'Amazon'),
 -- OS
 ('Page faults with FIFO', 'Reference string: 1, 2, 3, 4, 1, 2, 5, 1, 2, 3, 4, 5 with 3 frames and FIFO replacement. How many page faults occur?', 'Integer',
  '{"answer":"9"}', 'Simulating FIFO with 3 frames gives 9 faults (the classic Belady example).', 'Medium', 'OS', 'Memory Management', 'Microsoft'),
 ('Deadlock conditions', 'Which of the following is NOT one of the four necessary conditions for deadlock?', 'MCQ',
  '{"options":["Mutual exclusion","Hold and wait","Preemption","Circular wait"],"answer":"Preemption"}', 'The conditions are mutual exclusion, hold and wait, NO preemption and circular wait.', 'Easy', 'OS', 'Deadlocks', 'Oracle'),
 ('SJF average waiting time', 'Processes P1, P2, P3 arrive at time 0 with burst times 6, 8 and 3. What is the average waiting time under non-preemptive SJF?', 'MCQ',
  '{"options":["4","5","3","6"],"answer":"4"}', 'Order P3(3), P1(6), P2(8): waits 0, 3, 9, so the average is 12/3 = 4.', 'Medium', 'OS', 'CPU Scheduling', 'Cisco'),
 -- DBMS
 ('Normal form for transitive dependency', 'A relation in 2NF has a transitive dependency of a non-key attribute on the key. Which normal form does removing it achieve?', 'MCQ',
  '{"options":["1NF","3NF","BCNF","4NF"],"answer":"3NF"}', '3NF removes transitive dependencies of non-prime attributes on candidate keys.', 'Easy', 'DBMS', 'Normalization', 'Goldman Sachs'),
 ('ACID property for crash recovery', 'Which ACID property guarantees that committed changes survive a system crash?', 'MCQ',
  '{"options":["Atomicity","Consistency","Isolation","Durability"],"answer":"Durability"}', 'Durability: once committed, changes persist even after failures (via logs).', 'Easy', 'DBMS', 'Transactions', 'Deloitte'),
 ('Rows in a cross join', 'Table A has 5 rows and table B has 4 rows. How many rows does SELECT * FROM A CROSS JOIN B return?', 'Integer',
  '{"answer":"20"}', 'A cross join returns the Cartesian product: 5 x 4 = 20 rows.', 'Easy', 'DBMS', 'SQL', 'Wipro'),
 -- CN
 ('Hosts in a /26 subnet', 'How many usable host addresses are there in a /26 IPv4 subnet?', 'Integer',
  '{"answer":"62"}', '32 - 26 = 6 host bits: 2^6 = 64 addresses, minus network and broadcast = 62.', 'Medium', 'CN', 'IP Addressing', 'Cisco'),
 ('Transport protocol for DNS queries', 'Which transport protocol and port do standard DNS queries use by default?', 'MCQ',
  '{"options":["UDP 53","TCP 80","UDP 67","TCP 25"],"answer":"UDP 53"}', 'DNS queries use UDP port 53 by default (TCP 53 for large responses and zone transfers).', 'Easy', 'CN', 'Application Layer', 'Juspay'),
 ('OSI layer of a router', 'At which OSI layer does a router primarily operate?', 'MCQ',
  '{"options":["Data Link","Network","Transport","Physical"],"answer":"Network"}', 'Routers forward packets by IP address: the Network layer (Layer 3).', 'Easy', 'CN', 'OSI Model', 'TCS'),
 -- OOPS
 ('Runtime polymorphism', 'Which feature enables runtime polymorphism in Java?', 'MCQ',
  '{"options":["Method overloading","Method overriding","Constructors","Static methods"],"answer":"Method overriding"}', 'Overriding is resolved at runtime through dynamic dispatch; overloading is resolved at compile time.', 'Easy', 'OOPS', 'Polymorphism', 'Capgemini'),
 ('Diamond problem', 'Java avoids the diamond problem of multiple inheritance by not allowing multiple inheritance of what?', 'MCQ',
  '{"options":["Interfaces","Classes","Methods","Packages"],"answer":"Classes"}', 'A class can extend only one class; it can implement many interfaces.', 'Medium', 'OOPS', 'Inheritance', 'Amazon')
) AS v(title, description, problem_type, additional_info, solution, difficulty, category, sub_category, company)
WHERE NOT EXISTS (SELECT 1 FROM problems p WHERE p.title = v.title);
