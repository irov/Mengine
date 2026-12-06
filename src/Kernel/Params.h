#pragma once

#include "Kernel/Map.h"
#include "Kernel/ConstString.h"
#include "Kernel/FilePath.h"
#include "Kernel/String.h"
#include "Kernel/WString.h"
#include "Kernel/Factorable.h"
#include "Kernel/Color.h"

#include "Config/Variant.h"
#include "Config/StdDef.h"

namespace Mengine
{
    typedef std::nullptr_t ParamNull;
    typedef bool ParamBool;
    typedef int64_t ParamInteger;
    typedef double ParamDouble;
    typedef String ParamString;
    typedef WString ParamWString;
    typedef ConstString ParamConstString;
    typedef FilePath ParamFilePath;
    typedef FactorablePtr ParamFactorablePtr;
    typedef Color ParamColor;

    typedef Variant<ParamNull, ParamBool, ParamInteger, ParamDouble, ParamString, ParamWString, ParamConstString, ParamFilePath, ParamFactorablePtr, ParamColor> ParamVariant;

    typedef Map<ConstString, ParamVariant> Params;
}