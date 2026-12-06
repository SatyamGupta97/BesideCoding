-- Demo data for showing the site: more questions, demo users with practice history, two finished
-- contests with leaderboards, one upcoming contest, discussion posts and a moderation queue.
-- Run after db/schema.sql and db/sample-problems.sql. Safe to run more than once.
--   psql "$DATABASE_URL" -f db/demo-data.sql
--
-- Demo users have no password (password IS NULL), so nobody can sign in as them.
-- Remove everything this file added:
--   DELETE FROM discussion WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@demo.example.com');
--   DELETE FROM contests WHERE title LIKE 'OA Mock Contest #%';
--   DELETE FROM problem_submitted WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@demo.example.com');
--   DELETE FROM users WHERE email LIKE '%@demo.example.com';

BEGIN;

-- 1. More live questions --------------------------------------------------------------------
INSERT INTO problems (title, description, problem_type, additional_info, solution, difficulty, category, sub_category, company, status)
SELECT v.title, v.description, v.problem_type, v.additional_info, v.solution, v.difficulty, v.category, v.sub_category, v.company, 'Live'
FROM (VALUES
 -- Aptitude
 ('Simple interest on a deposit', 'What is the simple interest on Rs 5,000 at 8% per annum for 3 years (in rupees)?', 'Integer',
  '{"answer":"1200"}', 'SI = P x R x T / 100 = 5000 x 8 x 3 / 100 = 1200.', 'Easy', 'Aptitude', 'Interest', 'TCS'),
 ('Compound interest amount', 'Rs 10,000 is invested at 10% per annum compounded annually. What is the amount after 2 years (in rupees)?', 'Integer',
  '{"answer":"12100"}', 'A = 10000 x 1.1 x 1.1 = 12100.', 'Easy', 'Aptitude', 'Interest', 'Infosys'),
 ('Ratio of ages', 'The ages of A and B are in the ratio 3:5. After 6 years the ratio becomes 3:4. What is B''s present age in years?', 'Integer',
  '{"answer":"10"}', '(3x + 6)/(5x + 6) = 3/4 gives 12x + 24 = 15x + 18, so x = 2 and B = 5 x 2 = 10.', 'Medium', 'Aptitude', 'Ages', 'Wipro'),
 ('Filling and emptying pipes', 'Pipe A fills a tank in 6 hours and pipe B empties it in 9 hours. If both are opened together, how many hours does the tank take to fill?', 'Integer',
  '{"answer":"18"}', 'Net rate = 1/6 - 1/9 = 1/18 of the tank per hour, so 18 hours.', 'Medium', 'Aptitude', 'Pipes and Cisterns', 'Capgemini'),
 ('Arrangements of LEVEL', 'In how many distinct ways can the letters of the word LEVEL be arranged?', 'Integer',
  '{"answer":"30"}', '5 letters with L and E each repeated twice: 5! / (2! x 2!) = 120 / 4 = 30.', 'Medium', 'Aptitude', 'Permutations', 'Amazon'),
 ('Profit percentage', 'An article bought for Rs 800 is sold for Rs 920. What is the profit percentage?', 'MCQ',
  '{"options":["15%","12%","18%","20%"],"answer":"15%"}', 'Profit = 120, and 120 / 800 x 100 = 15%.', 'Easy', 'Aptitude', 'Profit and Loss', 'Cognizant'),
 ('Boat going downstream', 'A boat''s speed in still water is 12 km/h and the stream flows at 3 km/h. How many hours does it take to travel 45 km downstream?', 'Integer',
  '{"answer":"3"}', 'Downstream speed = 12 + 3 = 15 km/h, so time = 45 / 15 = 3 hours.', 'Easy', 'Aptitude', 'Boats and Streams', 'HCL'),
 ('Angle between clock hands', 'What is the angle (in degrees) between the hour and minute hands of a clock at 3:40?', 'Integer',
  '{"answer":"130"}', 'Angle = |30H - 5.5M| = |90 - 220| = 130 degrees.', 'Hard', 'Aptitude', 'Clocks', 'Goldman Sachs'),
 ('Next number in the series', 'Find the next number: 2, 6, 12, 20, 30, ?', 'Integer',
  '{"answer":"42"}', 'The terms are n(n + 1): 1x2, 2x3, 3x4, 4x5, 5x6, so next is 6x7 = 42.', 'Easy', 'Aptitude', 'Number Series', 'Accenture'),
 ('Sum of two dice', 'Two fair dice are rolled. What is the probability that the sum is 7?', 'MCQ',
  '{"options":["1/6","1/12","5/36","7/36"],"answer":"1/6"}', 'Six of the 36 outcomes sum to 7: (1,6), (2,5), (3,4), (4,3), (5,2), (6,1). 6/36 = 1/6.', 'Easy', 'Aptitude', 'Probability', 'Deloitte'),
 -- OS
 ('Cause of thrashing', 'What is the main cause of thrashing in a virtual memory system?', 'MCQ',
  '{"options":["Too few frames allocated, causing constant paging","A slow CPU scheduler","Too many CPU-bound processes","A large page size"],"answer":"Too few frames allocated, causing constant paging"}',
  'When processes do not have enough frames for their working sets, they page fault constantly and the CPU spends its time swapping pages.', 'Medium', 'OS', 'Memory Management', 'Microsoft'),
 ('Purpose of the Banker''s algorithm', 'The Banker''s algorithm is used for which deadlock-handling strategy?', 'MCQ',
  '{"options":["Deadlock prevention","Deadlock avoidance","Deadlock detection","Deadlock recovery"],"answer":"Deadlock avoidance"}',
  'It grants a request only if the system stays in a safe state, so it avoids deadlock rather than preventing one of its conditions.', 'Easy', 'OS', 'Deadlocks', 'Oracle'),
 ('Round robin waiting time', 'P1, P2 and P3 arrive at time 0 with burst times 5, 3 and 1. With round robin and a time quantum of 2, what is the average waiting time?', 'MCQ',
  '{"options":["4.33","5","3.67","4"],"answer":"4.33"}',
  'Order: P1(0-2), P2(2-4), P3(4-5), P1(5-7), P2(7-8), P1(8-9). Waiting = completion - burst: 4, 5, 4, so the average is 13/3 = 4.33.', 'Hard', 'OS', 'CPU Scheduling', 'Amazon'),
 ('Initial value of a mutex semaphore', 'A binary semaphore used for mutual exclusion should be initialised to which value?', 'Integer',
  '{"answer":"1"}', 'Value 1 lets exactly one process enter the critical section; the first wait() makes it 0.', 'Easy', 'OS', 'Synchronization', 'Cisco'),
 ('Page table entries', 'A system has 32-bit logical addresses and a 4 KB page size. How many entries does a single-level page table have?', 'Integer',
  '{"answer":"1048576"}', 'Offset = 12 bits (4 KB), so the page number has 20 bits: 2^20 = 1,048,576 entries.', 'Medium', 'OS', 'Memory Management', 'Qualcomm'),
 ('Scheduling that can starve', 'Which of these scheduling algorithms can cause starvation?', 'MCQ',
  '{"options":["First Come First Serve","Round Robin","Shortest Job First","None of these"],"answer":"Shortest Job First"}',
  'Long jobs can wait forever if short jobs keep arriving. FCFS and RR always serve every process eventually.', 'Easy', 'OS', 'CPU Scheduling', 'Infosys'),
 ('Page faults with LRU', 'Reference string: 7, 0, 1, 2, 0, 3, 0, 4 with 3 frames and LRU replacement. How many page faults occur?', 'Integer',
  '{"answer":"6"}', 'Faults on 7, 0, 1, 2 (evicts 7), 3 (evicts 1), 4 (evicts 2). The two references to 0 are hits: 6 faults.', 'Medium', 'OS', 'Memory Management', 'Adobe'),
 -- DBMS
 ('Key that allows NULL', 'Which of these constraints allows NULL values in standard SQL?', 'MCQ',
  '{"options":["Primary key","Unique key","Both","Neither"],"answer":"Unique key"}', 'A primary key is UNIQUE + NOT NULL. A unique key only forbids duplicate non-null values.', 'Easy', 'DBMS', 'Keys', 'TCS'),
 ('Isolation level for dirty reads', 'Which isolation level prevents dirty reads but still allows non-repeatable reads?', 'MCQ',
  '{"options":["Read Uncommitted","Read Committed","Repeatable Read","Serializable"],"answer":"Read Committed"}',
  'Read Committed only shows committed data, but a row can change between two reads in the same transaction.', 'Medium', 'DBMS', 'Transactions', 'Morgan Stanley'),
 ('Candidate key from dependencies', 'R(A, B, C, D) has functional dependencies A -> B, B -> C and C -> D. What is the candidate key?', 'MCQ',
  '{"options":["A","AB","B","ABCD"],"answer":"A"}', 'A+ = {A, B, C, D}, and A never appears on a right-hand side, so A alone is the only candidate key.', 'Medium', 'DBMS', 'Normalization', 'Oracle'),
 ('Filtering grouped rows', 'Which SQL clause filters groups after GROUP BY?', 'MCQ',
  '{"options":["WHERE","HAVING","ORDER BY","LIMIT"],"answer":"HAVING"}', 'WHERE filters rows before grouping; HAVING filters the groups produced by GROUP BY.', 'Easy', 'DBMS', 'SQL', 'Wipro'),
 ('Where a B+ tree keeps records', 'In a B+ tree index, where are the data records (or pointers to them) stored?', 'MCQ',
  '{"options":["Only in leaf nodes","Only in the root","In every node","Only in internal nodes"],"answer":"Only in leaf nodes"}',
  'Internal nodes only guide the search; all data pointers are in the leaves, which are linked for range scans.', 'Medium', 'DBMS', 'Indexing', 'Microsoft'),
 ('Removing all rows quickly', 'Which command removes all rows from a table without logging each row deletion?', 'MCQ',
  '{"options":["DELETE","TRUNCATE","DROP","REMOVE"],"answer":"TRUNCATE"}', 'TRUNCATE deallocates the data pages; DELETE logs every row; DROP removes the table itself.', 'Easy', 'DBMS', 'SQL', 'Accenture'),
 ('Counting superkeys', 'R(A, B, C) has A as its only candidate key. How many superkeys does R have?', 'Integer',
  '{"answer":"4"}', 'Any set containing A is a superkey: A plus any subset of {B, C} gives 2^2 = 4.', 'Hard', 'DBMS', 'Keys', 'Goldman Sachs'),
 -- CN
 ('Subnet mask for /27', 'What is the subnet mask for a /27 network?', 'MCQ',
  '{"options":["255.255.255.224","255.255.255.240","255.255.255.192","255.255.255.248"],"answer":"255.255.255.224"}',
  '27 ones: the last octet is 11100000 = 224.', 'Easy', 'CN', 'IP Addressing', 'Cisco'),
 ('TCP handshake segments', 'How many segments are exchanged in a TCP three-way handshake?', 'Integer',
  '{"answer":"3"}', 'SYN, SYN-ACK, ACK.', 'Easy', 'CN', 'Transport Layer', 'Juspay'),
 ('IP to MAC resolution', 'Which protocol finds the MAC address for a known IPv4 address on a local network?', 'MCQ',
  '{"options":["ARP","RARP","DNS","DHCP"],"answer":"ARP"}', 'ARP broadcasts "who has this IP?" and the owner replies with its MAC address.', 'Easy', 'CN', 'Network Layer', 'TCS'),
 ('Default HTTPS port', 'Which TCP port does HTTPS use by default?', 'Integer',
  '{"answer":"443"}', 'HTTP uses 80 and HTTPS uses 443.', 'Easy', 'CN', 'Application Layer', 'Infosys'),
 ('Go-Back-N window size', 'With 3-bit sequence numbers, what is the maximum sender window size in Go-Back-N?', 'Integer',
  '{"answer":"7"}', 'Go-Back-N allows at most 2^n - 1 = 7 outstanding frames.', 'Medium', 'CN', 'Data Link Layer', 'Qualcomm'),
 ('Connectionless protocol', 'Which of these is a connectionless transport protocol?', 'MCQ',
  '{"options":["TCP","UDP","FTP","SMTP"],"answer":"UDP"}', 'UDP sends datagrams without setting up a connection; TCP is connection-oriented.', 'Easy', 'CN', 'Transport Layer', 'Cognizant'),
 ('Transmission delay', 'How many milliseconds does it take to transmit a 1,000-byte packet on a 1 Mbps link?', 'Integer',
  '{"answer":"8"}', '1000 bytes = 8000 bits; 8000 / 1,000,000 = 0.008 s = 8 ms.', 'Medium', 'CN', 'Delays', 'Arista'),
 -- OOPS
 ('Not a pillar of OOP', 'Which of these is NOT one of the four pillars of object-oriented programming?', 'MCQ',
  '{"options":["Encapsulation","Inheritance","Polymorphism","Compilation"],"answer":"Compilation"}', 'The pillars are encapsulation, abstraction, inheritance and polymorphism.', 'Easy', 'OOPS', 'Basics', 'Capgemini'),
 ('Constructor in an abstract class', 'Can an abstract class in Java have a constructor?', 'MCQ',
  '{"options":["Yes","No","Only if it has no abstract methods","Only a private one"],"answer":"Yes"}',
  'It cannot be instantiated directly, but its constructor runs when a subclass is created (via super()).', 'Medium', 'OOPS', 'Abstraction', 'Infosys'),
 ('Package and subclass access', 'Which Java access modifier makes a member visible in its package and in subclasses in other packages?', 'MCQ',
  '{"options":["private","default","protected","public"],"answer":"protected"}', 'protected = package access + access from subclasses anywhere.', 'Easy', 'OOPS', 'Encapsulation', 'Wipro'),
 ('The L in SOLID', 'What does the L in the SOLID principles stand for?', 'MCQ',
  '{"options":["Liskov Substitution Principle","Law of Demeter","Loose Coupling Principle","Layered Architecture"],"answer":"Liskov Substitution Principle"}',
  'Objects of a subclass should be usable wherever the base class is expected without breaking correctness.', 'Medium', 'OOPS', 'Design Principles', 'Atlassian'),
 ('Static method in a subclass', 'A subclass declares a static method with the same signature as a static method in its parent. What is this called?', 'MCQ',
  '{"options":["Method overriding","Method hiding","Compile-time error","Runtime error"],"answer":"Method hiding"}',
  'Static methods are bound at compile time by the reference type, so the subclass method hides the parent''s rather than overriding it.', 'Hard', 'OOPS', 'Polymorphism', 'Amazon'),
 ('Pattern with one instance', 'Which design pattern ensures a class has only one instance with a global access point?', 'MCQ',
  '{"options":["Factory","Singleton","Observer","Builder"],"answer":"Singleton"}', 'Singleton keeps a private constructor and a static accessor that returns the single instance.', 'Easy', 'OOPS', 'Design Patterns', 'Paytm')
) AS v(title, description, problem_type, additional_info, solution, difficulty, category, sub_category, company)
WHERE NOT EXISTS (SELECT 1 FROM problems p WHERE p.title = v.title);

-- Contributed questions waiting for an admin (shows the moderation queue in /admin).
INSERT INTO problems (title, description, problem_type, additional_info, solution, difficulty, category, sub_category, company, status)
SELECT v.*, 'Need_Approval'
FROM (VALUES
 ('Mixture of two milk solutions', 'In what ratio must milk at Rs 40/litre be mixed with milk at Rs 60/litre to get a mixture worth Rs 48/litre?', 'MCQ',
  '{"options":["3:2","2:3","1:1","4:1"],"answer":"3:2"}', 'Alligation: (60 - 48) : (48 - 40) = 12 : 8 = 3 : 2.', 'Medium', 'Aptitude', 'Mixtures', 'Infosys'),
 ('Benefit of virtual memory', 'What is the main benefit of virtual memory?', 'MCQ',
  '{"options":["Programs can be larger than physical memory","Faster CPU clock","No page faults","Smaller disk usage"],"answer":"Programs can be larger than physical memory"}',
  'Only the pages in use need to be in RAM, so a process''s address space can exceed physical memory.', 'Easy', 'OS', 'Memory Management', 'TCS'),
 ('Normal form for multivalued dependencies', 'Which normal form deals with multivalued dependencies?', 'MCQ',
  '{"options":["3NF","BCNF","4NF","5NF"],"answer":"4NF"}', '4NF requires that every non-trivial multivalued dependency has a superkey on its left side.', 'Hard', 'DBMS', 'Normalization', 'Oracle')
) AS v(title, description, problem_type, additional_info, solution, difficulty, category, sub_category, company)
WHERE NOT EXISTS (SELECT 1 FROM problems p WHERE p.title = v.title);

-- Views and likes so the problem list does not look brand new.
UPDATE problems
SET views    = 40 + get_byte(decode(md5(title), 'hex'), 0) * 2,
    likes    = 3 + get_byte(decode(md5(title), 'hex'), 1) % 25,
    dislikes = get_byte(decode(md5(title), 'hex'), 2) % 4
WHERE status = 'Live' AND views = 0;

-- 2. Demo users (no password: they cannot sign in) -----------------------------------------
INSERT INTO users (name, email, password, bio, college_or_company, coins, streak, rating, status, created_date)
SELECT v.name, v.email, NULL, v.bio, v.org, v.coins, v.streak, v.rating, 'active',
       (now() AT TIME ZONE 'utc') - make_interval(days => v.joined_days_ago)
FROM (VALUES
 ('aarav_k',   'aarav_k@demo.example.com',   'Final year CSE. Preparing for product-company OAs.',      'NIT Trichy',      420, 21, 1712, 75),
 ('priya.s',   'priya.s@demo.example.com',   'DBMS and OS nerd. Interning this summer.',                 'BITS Pilani',     380, 14, 1655, 70),
 ('rohan_dev', 'rohan_dev@demo.example.com', 'Backend developer brushing up on CN fundamentals.',        'Infosys',         260,  9, 1540, 68),
 ('neha-m',    'neha-m@demo.example.com',    'Aptitude every morning, LeetCode every evening.',          'VIT Vellore',     300, 30, 1601, 66),
 ('karthik_r', 'karthik_r@demo.example.com', 'Placement season prep.',                                   'IIIT Hyderabad',  210,  5, 1488, 60),
 ('ananya_j',  'ananya_j@demo.example.com',  'Learning OOP design patterns one at a time.',              'DTU',             150,  3, 1432, 52),
 ('vikram.p',  'vikram.p@demo.example.com',  'Switching from mechanical to software.',                   'PES University',   90,  2, 1390, 45),
 ('sneha_t',   'sneha_t@demo.example.com',   'Here for the weekly mock contests.',                       'Manipal',         120,  4, 1415, 40)
) AS v(name, email, bio, org, coins, streak, rating, joined_days_ago)
WHERE NOT EXISTS (SELECT 1 FROM users u WHERE LOWER(u.email) = v.email);

-- Skill level (0-100) per demo user: the chance of solving a question. Used below.
CREATE TEMP TABLE demo_skill (email TEXT PRIMARY KEY, skill INT) ON COMMIT DROP;
INSERT INTO demo_skill VALUES
 ('aarav_k@demo.example.com', 88), ('priya.s@demo.example.com', 82), ('rohan_dev@demo.example.com', 70),
 ('neha-m@demo.example.com', 75), ('karthik_r@demo.example.com', 60), ('ananya_j@demo.example.com', 48),
 ('vikram.p@demo.example.com', 35), ('sneha_t@demo.example.com', 42);

-- 3. Practice history over the last 60 days (only for demo users without any yet) ----------
INSERT INTO problem_submitted (problem_id, user_id, submitted_time, submitted_status)
SELECT p.id, u.id,
       (now() AT TIME ZONE 'utc')
         - make_interval(days => get_byte(h.b, 1) % 60, hours => get_byte(h.b, 2) % 24, mins => get_byte(h.b, 3) % 60),
       CASE WHEN get_byte(h.b, 0) * 100 / 256 < s.skill THEN 'solved' ELSE 'unsolved' END
FROM users u
JOIN demo_skill s ON s.email = u.email
CROSS JOIN problems p
CROSS JOIN LATERAL (SELECT decode(md5(u.name || '|' || p.title), 'hex') AS b) h
WHERE p.status = 'Live'
  AND get_byte(h.b, 4) * 100 / 256 < 40 + s.skill / 2          -- not everyone attempts every question
  AND NOT EXISTS (SELECT 1 FROM problem_submitted ps WHERE ps.user_id = u.id);

UPDATE users u
SET total_problems_solved = (SELECT COUNT(DISTINCT problem_id) FROM problem_submitted ps
                             WHERE ps.user_id = u.id AND ps.submitted_status = 'solved')
WHERE u.email LIKE '%@demo.example.com';

-- 4. Contests: two finished, one upcoming ---------------------------------------------------
INSERT INTO contests (title, description, start_time, end_time, visible)
SELECT v.title, v.description,
       date_trunc('hour', now() AT TIME ZONE 'utc') + make_interval(days => v.start_day, hours => 0),
       date_trunc('hour', now() AT TIME ZONE 'utc') + make_interval(days => v.start_day, mins => 90),
       TRUE
FROM (VALUES
 ('OA Mock Contest #1', 'A 90-minute mixed OA round: aptitude, OS, DBMS and CN. +4 for a correct answer, -1 for a wrong one.', -14),
 ('OA Mock Contest #2', 'Service-company style OA: quick aptitude plus core CS fundamentals. +4 / -1 marking.', -7),
 ('OA Mock Contest #3', 'Product-company style OA with harder OS and DBMS questions. +4 / -1 marking. Join when it starts!', 3)
) AS v(title, description, start_day)
WHERE NOT EXISTS (SELECT 1 FROM contests c WHERE c.title = v.title);

INSERT INTO contest_problem (contest_id, problem_id)
SELECT c.id, p.id
FROM (VALUES
 ('OA Mock Contest #1', 'Successive discounts'), ('OA Mock Contest #1', 'Page faults with FIFO'),
 ('OA Mock Contest #1', 'ACID property for crash recovery'), ('OA Mock Contest #1', 'Hosts in a /26 subnet'),
 ('OA Mock Contest #1', 'Runtime polymorphism'),
 ('OA Mock Contest #2', 'Work together'), ('OA Mock Contest #2', 'Deadlock conditions'),
 ('OA Mock Contest #2', 'Rows in a cross join'), ('OA Mock Contest #2', 'Transport protocol for DNS queries'),
 ('OA Mock Contest #2', 'Angle between clock hands'),
 ('OA Mock Contest #3', 'Round robin waiting time'), ('OA Mock Contest #3', 'Counting superkeys'),
 ('OA Mock Contest #3', 'Go-Back-N window size'), ('OA Mock Contest #3', 'Static method in a subclass')
) AS v(contest_title, problem_title)
JOIN contests c ON c.title = v.contest_title
JOIN problems p ON p.title = v.problem_title
WHERE NOT EXISTS (SELECT 1 FROM contest_problem cp WHERE cp.contest_id = c.id AND cp.problem_id = p.id);

-- Participants of the finished contests (a couple of users skipped contest #2).
INSERT INTO contest_participant (user_id, contest_id, joined_at, ended)
SELECT u.id, c.id, c.start_time + make_interval(mins => get_byte(decode(md5(u.name || c.title), 'hex'), 0) % 5), TRUE
FROM users u
JOIN demo_skill s ON s.email = u.email
JOIN contests c ON c.title IN ('OA Mock Contest #1', 'OA Mock Contest #2')
WHERE NOT (c.title = 'OA Mock Contest #2' AND u.name IN ('vikram.p', 'karthik_r'))
ON CONFLICT (user_id, contest_id) DO NOTHING;

-- Their answers, which the leaderboard scores.
INSERT INTO contest_submissions (user_id, contest_id, problem_id, answer, is_correct, submitted_at)
SELECT cpart.user_id, c.id, p.id,
       CASE WHEN get_byte(h.b, 0) * 100 / 256 < s.skill THEN p.additional_info::json ->> 'answer' ELSE 'wrong answer' END,
       get_byte(h.b, 0) * 100 / 256 < s.skill,
       c.start_time + make_interval(mins => 5 + get_byte(h.b, 1) % 80, secs => get_byte(h.b, 2) % 60)
FROM contest_participant cpart
JOIN users u ON u.id = cpart.user_id
JOIN demo_skill s ON s.email = u.email
JOIN contests c ON c.id = cpart.contest_id
JOIN contest_problem cp ON cp.contest_id = c.id
JOIN problems p ON p.id = cp.problem_id
CROSS JOIN LATERAL (SELECT decode(md5(u.name || '|' || c.title || '|' || p.title), 'hex') AS b) h
WHERE get_byte(h.b, 3) % 10 <> 0                                 -- a few questions left unanswered
ON CONFLICT (user_id, contest_id, problem_id) DO NOTHING;

-- 5. Discussion posts -----------------------------------------------------------------------
INSERT INTO discussion (user_id, title, description, likes, dislikes, views, type, created_at)
SELECT u.id, v.title, v.description, v.likes, 0, v.views, v.type,
       (now() AT TIME ZONE 'utc') - make_interval(days => v.days_ago, hours => v.days_ago * 3 % 24)
FROM (VALUES
 ('aarav_k', 'Amazon OA experience: what the non-coding section looked like',
  'Two coding questions plus a 20-question MCQ round: 6 OS (paging, scheduling), 5 DBMS (normalization, SQL output), 5 CN (subnetting!) and 4 aptitude. Subnetting and SQL GROUP BY output questions were the trickiest. Practise /26 and /27 subnet maths until it is instant.',
  'Interview', 42, 380, 2),
 ('priya.s', 'Cheat sheet: normal forms in 5 lines',
  '1NF: atomic values. 2NF: 1NF + no partial dependency on a composite key. 3NF: 2NF + no transitive dependency of non-key attributes. BCNF: every determinant is a superkey. 4NF: no non-trivial multivalued dependencies.',
  'Article', 57, 512, 5),
 ('neha-m', 'How do you solve clock angle questions fast?',
  'I keep getting stuck on these in mock tests. Is there a formula that always works, including times like 3:40?',
  'Question', 12, 140, 1),
 ('karthik_r', 'Re: clock angles - the formula',
  'Angle = |30H - 5.5M|. If the result is above 180, subtract it from 360. For 3:40: |90 - 220| = 130 degrees.',
  'Article', 18, 165, 1),
 ('rohan_dev', 'OA Mock Contest #2 discussion',
  'The clock angle question was the hardest. Cross join rows was a free 4 points. What did everyone get on the DNS one?',
  'Contest', 9, 98, 6),
 ('ananya_j', 'TCS NQT: is OOPS asked in the MCQ section?',
  'Going through previous papers I only see aptitude and reasoning. Did anyone get OOP or DBMS questions in NQT?',
  'Question', 6, 77, 3),
 ('vikram.p', 'Non-CS background: my 30-day plan for OS, DBMS and CN',
  'Week 1: OS process scheduling and deadlocks. Week 2: memory management and paging problems. Week 3: DBMS keys, normalization and SQL. Week 4: CN layers, subnetting and TCP/UDP. One mock contest every weekend.',
  'Article', 31, 260, 9),
 ('sneha_t', 'Infosys interview: OS questions I was asked',
  'Difference between process and thread, what thrashing is, how the Banker''s algorithm avoids deadlock, and a round robin waiting-time calculation on paper.',
  'Interview', 24, 205, 12)
) AS v(user_name, title, description, type, likes, views, days_ago)
JOIN users u ON u.name = v.user_name AND u.email LIKE '%@demo.example.com'
WHERE NOT EXISTS (SELECT 1 FROM discussion d WHERE d.title = v.title);

COMMIT;
