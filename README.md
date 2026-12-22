# CiDiff

Awesome differ for CI build logs

## Installation

### From source

Install JDK 21, then clone and compile the repository.

```bash
git clone https://github.com/labri-progress/cidiff.git
cd cidiff
./gradlew build
```

The installed launcher is `build/install/cidiff-shadow/bin/cidiff`.

## Usage

The command line is defined as such:

```bash
cidiff LEFT_LOG_FILE RIGHT_LOG_FILE -o KEY VALUE -o KEY VALUE
```

With `LEFT_LOG_FILE` the path the original log file and `RIGHT_LOG_FILE` the path to the modified log file.

Options can be provided after these two mandatory arguments using the following syntax: `-o KEY VALUE`.

Available options are described when you run the program without any arguments

# Citation

If you CiDiff in an academic work, we would love if you cite the following article:

```bibtex
@article{10.1145/3728966,
author = {Hubner, Nicolas and Falleri, Jean-R{\'e}my and Uricaru, Raluca and Degueule, Thomas and Durieux, Thomas},
title = {What Happened in This Pipeline? Diffing Build Logs with CiDiff},
year = {2025},
issue_date = {July 2025},
publisher = {Association for Computing Machinery},
address = {New York, NY, USA},
volume = {2},
number = {ISSTA},
url = {https://doi.org/10.1145/3728966},
doi = {10.1145/3728966},
journal = {Proc. ACM Softw. Eng.},
month = jun,
articleno = {ISSTA089},
numpages = {22},
keywords = {Continuous integration, Build logs, Log differencing}
}
```

