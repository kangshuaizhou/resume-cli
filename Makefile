APP=resume-cli
JAR=target/$(APP).jar

.PHONY: build test run help desktop mock-parse mock-extract mock-score mock-rank mock-compare mock-anon docker-build docker-run clean

build:
	mvn -DskipTests package

test:
	mvn test

run: build
	java -jar $(JAR) $(ARGS)

desktop: build
	java -Dloader.main=com.resume.cli.desktop.ResumeDesktopMain -jar $(JAR)

help: build
	java -jar $(JAR) --help

mock-parse: build
	java -jar $(JAR) parse ./examples/sample.pdf --mock

mock-extract: build
	java -jar $(JAR) extract ./examples/sample.pdf --mock --output ./examples/result.json

mock-score: build
	java -jar $(JAR) score ./examples/sample.pdf --jd ./examples/jd.txt --mock --output ./examples/score.json

mock-rank: build
	java -jar $(JAR) rank ./examples --jd ./examples/jd.txt --mock --format html --output ./examples/rank.html

mock-compare: build
	java -jar $(JAR) compare ./examples/sample.pdf --jd ./examples/jd.txt --jd ./examples/jd-backend.txt --mock -f html -o ./examples/compare.html

mock-anon: build
	java -jar $(JAR) anonymize ./examples/sample.pdf --mock -o ./examples/anon.json

docker-build:
	docker build -t $(APP):2.1.0 .

docker-run:
	docker run --rm -e OPENAI_API_KEY=$(OPENAI_API_KEY) $(APP):2.1.0 --help

clean:
	mvn clean
	rm -rf data/vector-cache/* data/metrics/*
