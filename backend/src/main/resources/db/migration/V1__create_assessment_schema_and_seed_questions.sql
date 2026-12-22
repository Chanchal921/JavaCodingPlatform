CREATE TABLE questions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(160) NOT NULL,
    description TEXT NOT NULL,
    difficulty VARCHAR(32) NOT NULL,
    input_format TEXT NOT NULL,
    output_format TEXT NOT NULL,
    question_constraints TEXT NOT NULL,
    starter_code TEXT NOT NULL,
    sample_input TEXT NOT NULL,
    sample_output TEXT NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB;

CREATE TABLE test_cases (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_id BIGINT NOT NULL,
    case_number INT NOT NULL,
    input_data TEXT NOT NULL,
    expected_output TEXT NOT NULL,
    is_hidden BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    CONSTRAINT fk_test_cases_question FOREIGN KEY (question_id) REFERENCES questions (id),
    CONSTRAINT uq_test_cases_question_number UNIQUE (question_id, case_number)
) ENGINE=InnoDB;

CREATE TABLE submissions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_id BIGINT NOT NULL,
    source_code MEDIUMTEXT NOT NULL,
    status VARCHAR(40) NOT NULL,
    total_test_cases INT NOT NULL,
    passed_test_cases INT NOT NULL,
    failed_test_cases INT NOT NULL,
    compilation_status VARCHAR(24) NOT NULL,
    execution_status VARCHAR(24) NOT NULL,
    execution_time_ms BIGINT NOT NULL,
    results_json LONGTEXT NOT NULL,
    submitted_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_submissions_question FOREIGN KEY (question_id) REFERENCES questions (id),
    INDEX idx_submissions_question (question_id)
) ENGINE=InnoDB;

INSERT INTO questions
    (id, title, description, difficulty, input_format, output_format, question_constraints,
     starter_code, sample_input, sample_output)
VALUES
    (1, 'Two Sum', 'Given an integer n followed by n integers, and then a target value, find the indices of two distinct values in the array that add up to the target. Print the indices separated by a space.',
     'Easy', 'The first line contains n. The second line contains n integers. The final line contains the target.',
     'Print two zero-based indices separated by one space.',
     '2 <= n <= 10000. Each array value is between -1000000000 and 1000000000.',
     'import java.util.Scanner;\n\npublic class Main {\n    public static void main(String[] args) {\n        Scanner scanner = new Scanner(System.in);\n\n        // Write your solution here.\n    }\n}',
     '4\n2 7 11 15\n9\n', '0 1\n'),
    (2, 'Reverse a String', 'Read a line of text and print the text with its characters in reverse order.',
     'Easy', 'A single line containing the input string.', 'Print the reversed string on one line.',
     'The string length is between 1 and 1000 characters.',
     'import java.util.Scanner;\n\npublic class Main {\n    public static void main(String[] args) {\n        Scanner scanner = new Scanner(System.in);\n\n        // Write your solution here.\n    }\n}',
     'hello\n', 'olleh\n'),
    (3, 'Palindrome Number', 'Read an integer and determine whether it reads the same forward and backward. Print true or false.',
     'Easy', 'A single integer.', 'Print true if the number is a palindrome, otherwise print false.',
     '-2147483648 <= number <= 2147483647.',
     'import java.util.Scanner;\n\npublic class Main {\n    public static void main(String[] args) {\n        Scanner scanner = new Scanner(System.in);\n\n        // Write your solution here.\n    }\n}',
     '121\n', 'true\n'),
    (4, 'Find Maximum Element in an Array', 'Read n integers and find the maximum element in the array.',
     'Easy', 'The first line contains n. The second line contains n integers.',
     'Print the maximum integer.',
     '1 <= n <= 10000. Each value is between -1000000000 and 1000000000.',
     'import java.util.Scanner;\n\npublic class Main {\n    public static void main(String[] args) {\n        Scanner scanner = new Scanner(System.in);\n\n        // Write your solution here.\n    }\n}',
     '5\n8 3 10 2 6\n', '10\n'),
    (5, 'Fibonacci Number', 'Read a non-negative integer n and print the nth Fibonacci number. Fibonacci numbering starts at 0: F0 = 0 and F1 = 1.',
     'Medium', 'A single integer n.', 'Print the nth Fibonacci number.',
     '0 <= n <= 45.',
     'import java.util.Scanner;\n\npublic class Main {\n    public static void main(String[] args) {\n        Scanner scanner = new Scanner(System.in);\n\n        // Write your solution here.\n    }\n}',
     '10\n', '55\n');

INSERT INTO test_cases (question_id, case_number, input_data, expected_output, is_hidden) VALUES
    (1, 1, '4\n2 7 11 15\n9\n', '0 1\n', TRUE),
    (1, 2, '3\n3 2 4\n6\n', '1 2\n', TRUE),
    (1, 3, '3\n-3 4 3\n0\n', '0 2\n', TRUE),
    (2, 1, 'hello\n', 'olleh\n', TRUE),
    (2, 2, 'assessment\n', 'tnemssessa\n', TRUE),
    (2, 3, 'A man a plan\n', 'nalp a nam A\n', TRUE),
    (3, 1, '121\n', 'true\n', TRUE),
    (3, 2, '-121\n', 'false\n', TRUE),
    (3, 3, '10\n', 'false\n', TRUE),
    (4, 1, '5\n8 3 10 2 6\n', '10\n', TRUE),
    (4, 2, '4\n-7 -1 -5 -12\n', '-1\n', TRUE),
    (4, 3, '1\n42\n', '42\n', TRUE),
    (5, 1, '0\n', '0\n', TRUE),
    (5, 2, '10\n', '55\n', TRUE),
    (5, 3, '45\n', '1134903170\n', TRUE);
