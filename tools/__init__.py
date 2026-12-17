import sys

if sys.version_info < (3, 12):  # noqa: UP036
    sys.exit("the tools need Python 3.12 or newer")
