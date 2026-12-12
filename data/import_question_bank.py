"""Convert Drillion's question and answer CSV files to its local JSON bank."""

import argparse
import csv
import json
import unicodedata
from pathlib import Path


def read_questions(path):
    questions = {}
    fallback_ids = []
    with path.open(encoding="utf-8-sig", newline="") as source:
        rows = csv.DictReader(source)
        base_fields = ["question_id", "prompt", "fallback"]
        if rows.fieldnames not in (base_fields, base_fields + ["group"],
                                    base_fields + ["group", "source_groups"]):
            raise ValueError(f"{path}: expected question_id,prompt,fallback with optional group and source_groups")
        for row in rows:
            question_id = int(row["question_id"])
            prompt = row["prompt"].strip()
            fallback = row["fallback"].strip().lower()
            if question_id < 1 or question_id in questions or not prompt:
                raise ValueError(f"{path}:{rows.line_num}: invalid or duplicate question")
            if fallback not in {"true", "false"}:
                raise ValueError(f"{path}:{rows.line_num}: fallback must be true or false")
            questions[question_id] = {"id": question_id, "text": prompt}
            if "group" in row:
                group = (row["group"] or "").strip()
                if not group:
                    raise ValueError(f"{path}:{rows.line_num}: group must not be blank")
                questions[question_id]["group"] = group
            if row.get("source_groups"):
                source_groups = [group.strip() for group in row["source_groups"].split("|")]
                if not all(source_groups):
                    raise ValueError(f"{path}:{rows.line_num}: source groups must not be blank")
                questions[question_id]["sourceGroups"] = source_groups
            if fallback == "true":
                fallback_ids.append(question_id)
    if len(questions) < 7 or not fallback_ids:
        raise ValueError("the bank needs at least seven questions and a fallback pool")
    return questions, fallback_ids


def normalize_answer(answer):
    characters = []
    latin_base = False
    for char in unicodedata.normalize("NFD", answer.strip().lower()):
        if unicodedata.category(char).startswith("M"):
            if latin_base:
                continue
        else:
            latin_base = unicodedata.name(char, "").startswith("LATIN ")
        characters.append(char)
    return unicodedata.normalize("NFC", "".join(characters))


def read_answers(path, questions):
    catalog = {}
    covered = set()
    with path.open(encoding="utf-8-sig", newline="") as source:
        rows = csv.DictReader(source)
        fields = ["question_id", "answer", "points"]
        if rows.fieldnames not in (fields, fields + ["follow_up_ids"]):
            raise ValueError(f"{path}: expected question_id,answer,points with optional follow_up_ids")
        for row in rows:
            question_id = int(row["question_id"])
            answer = row["answer"].strip()
            points = int(row["points"])
            if question_id not in questions or not answer or not 1 <= points <= 100:
                raise ValueError(f"{path}:{rows.line_num}: invalid question, answer, or points")
            keyword = normalize_answer(answer)
            entry = catalog.setdefault(keyword, {"text": answer, "rarityByQuestionId": {}})
            if question_id in entry["rarityByQuestionId"]:
                raise ValueError(f"{path}:{rows.line_num}: duplicate answer for question {question_id}")
            entry["rarityByQuestionId"][question_id] = points
            if row.get("follow_up_ids"):
                targets = [int(target) for target in row["follow_up_ids"].split("|")]
                if question_id in targets or len(set(targets)) != len(targets) or any(
                        target not in questions for target in targets):
                    raise ValueError(f"{path}:{rows.line_num}: invalid or duplicate follow-up ID")
                entry.setdefault("followUpByQuestionId", {})[question_id] = targets
            covered.add(question_id)
    missing = sorted(questions.keys() - covered)
    if missing:
        raise ValueError(f"questions without answers: {missing}")
    return list(catalog.values())


def main():
    data_dir = Path(__file__).resolve().parent
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--questions", type=Path, default=data_dir / "questions.csv")
    parser.add_argument("--answers", type=Path, default=data_dir / "answers.csv")
    parser.add_argument("--output-dir", type=Path, default=data_dir.parent / "src/main/resources")
    parser.add_argument("--minimum-matching-prompts", type=int)
    options = parser.parse_args()

    questions, fallback_ids = read_questions(options.questions)
    answers = read_answers(options.answers, questions)
    question_data = {"fallbackQuestionIds": fallback_ids, "questions": list(questions.values())}
    answer_data = {"answers": answers}
    if options.minimum_matching_prompts is not None:
        if options.minimum_matching_prompts < 1:
            parser.error("--minimum-matching-prompts must be positive")
        answer_data["minimumMatchingPrompts"] = options.minimum_matching_prompts

    # Validate both inputs and serialize both outputs before writing either file.
    outputs = {
        "questions.json": json.dumps(question_data, ensure_ascii=False, indent=2) + "\n",
        "answers.json": json.dumps(answer_data, ensure_ascii=False, indent=2) + "\n",
    }
    options.output_dir.mkdir(parents=True, exist_ok=True)
    for filename, contents in outputs.items():
        (options.output_dir / filename).write_text(contents, encoding="utf-8")
    print(f"Wrote {len(questions)} questions and {len(answers)} distinct answers.")


if __name__ == "__main__":
    main()
